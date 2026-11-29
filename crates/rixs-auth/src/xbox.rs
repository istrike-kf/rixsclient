//! Do token da Microsoft até a sessão do Minecraft:
//! Xbox Live → XSTS → `login_with_xbox` → posse do jogo → perfil.

use crate::config::MsaConfig;
use crate::error::AuthError;
use serde::Deserialize;
use serde_json::json;
use std::fmt;

/// Sessão pronta para abrir o jogo com conta original.
#[derive(Clone, PartialEq, Eq)]
pub struct MinecraftSession {
    pub access_token: String,
    /// Quando o token expira (segundos desde 1970).
    pub expires_at: u64,
    /// UUID com hífens.
    pub uuid: String,
    pub name: String,
}

impl fmt::Debug for MinecraftSession {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("MinecraftSession")
            .field("access_token", &"<oculto>")
            .field("expires_at", &self.expires_at)
            .field("uuid", &self.uuid)
            .field("name", &self.name)
            .finish()
    }
}

#[derive(Deserialize)]
#[serde(rename_all = "PascalCase")]
struct XboxReply {
    token: String,
    display_claims: DisplayClaims,
}
#[derive(Deserialize)]
struct DisplayClaims {
    xui: Vec<Xui>,
}
#[derive(Deserialize)]
struct Xui {
    uhs: String,
}
#[derive(Deserialize)]
struct XstsError {
    #[serde(rename = "XErr")]
    xerr: u64,
    #[serde(rename = "Redirect", default)]
    redirect: Option<String>,
}
#[derive(Deserialize)]
struct McLogin {
    access_token: String,
    expires_in: u64,
}
#[derive(Deserialize)]
struct Entitlements {
    #[serde(default)]
    items: Vec<Entitlement>,
}
#[derive(Deserialize)]
struct Entitlement {
    name: String,
}
#[derive(Deserialize)]
struct Profile {
    id: String,
    name: String,
}

/// Formata um UUID sem hífens (`0123...`) no formato com hífens.
#[must_use]
pub fn hyphenate_uuid(raw: &str) -> String {
    if raw.len() != 32 {
        return raw.to_owned();
    }
    format!(
        "{}-{}-{}-{}-{}",
        &raw[0..8],
        &raw[8..12],
        &raw[12..16],
        &raw[16..20],
        &raw[20..32]
    )
}

fn now_secs() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map_or(0, |d| d.as_secs())
}

fn server_error(service: &'static str, status: reqwest::StatusCode) -> AuthError {
    if status.as_u16() == 429 {
        AuthError::RateLimited
    } else {
        AuthError::Server {
            service,
            status: status.as_u16(),
        }
    }
}

/// Faz a cadeia inteira a partir do `access_token` da Microsoft.
///
/// # Errors
/// Erros XSTS traduzidos, conta sem o jogo, sem perfil, client ID não liberado pela Mojang, rede.
pub async fn minecraft_session(
    http: &reqwest::Client,
    config: &MsaConfig,
    msa_access_token: &str,
) -> Result<MinecraftSession, AuthError> {
    let e = &config.endpoints;

    // 1. Xbox Live
    let resp = http
        .post(format!("{}/user/authenticate", e.xbox_user))
        .header("Accept", "application/json")
        .json(&json!({
            "Properties": {
                "AuthMethod": "RPS",
                "SiteName": "user.auth.xboxlive.com",
                "RpsTicket": format!("d={msa_access_token}"),
            },
            "RelyingParty": "http://auth.xboxlive.com",
            "TokenType": "JWT",
        }))
        .send()
        .await?;
    if !resp.status().is_success() {
        return Err(server_error("Xbox Live", resp.status()));
    }
    let xbl: XboxReply = resp.json().await.map_err(|_| AuthError::InvalidResponse {
        service: "Xbox Live",
    })?;

    // 2. XSTS
    let resp = http
        .post(format!("{}/xsts/authorize", e.xsts))
        .header("Accept", "application/json")
        .json(&json!({
            "Properties": { "SandboxId": "RETAIL", "UserTokens": [xbl.token] },
            "RelyingParty": "rp://api.minecraftservices.com/",
            "TokenType": "JWT",
        }))
        .send()
        .await?;
    let status = resp.status();
    if status.as_u16() == 401 {
        let err: XstsError = resp
            .json()
            .await
            .map_err(|_| AuthError::InvalidResponse { service: "XSTS" })?;
        return Err(AuthError::xsts(err.xerr, err.redirect));
    }
    if !status.is_success() {
        return Err(server_error("XSTS", status));
    }
    let xsts: XboxReply = resp
        .json()
        .await
        .map_err(|_| AuthError::InvalidResponse { service: "XSTS" })?;
    let uhs = xsts
        .display_claims
        .xui
        .first()
        .map(|x| x.uhs.clone())
        .ok_or(AuthError::InvalidResponse { service: "XSTS" })?;

    // 3. Minecraft
    let resp = http
        .post(format!("{}/authentication/login_with_xbox", e.minecraft))
        .json(&json!({ "identityToken": format!("XBL3.0 x={uhs};{}", xsts.token) }))
        .send()
        .await?;
    let status = resp.status();
    if status.as_u16() == 403 {
        // "Invalid app registration": a Mojang ainda não liberou este client ID.
        return Err(AuthError::NotApproved);
    }
    if !status.is_success() {
        return Err(server_error("Minecraft", status));
    }
    let mc: McLogin = resp.json().await.map_err(|_| AuthError::InvalidResponse {
        service: "Minecraft",
    })?;

    // 4. Posse do jogo
    let resp = http
        .get(format!("{}/entitlements/mcstore", e.minecraft))
        .bearer_auth(&mc.access_token)
        .send()
        .await?;
    if !resp.status().is_success() {
        return Err(server_error("Minecraft", resp.status()));
    }
    let ent: Entitlements = resp.json().await.map_err(|_| AuthError::InvalidResponse {
        service: "Minecraft",
    })?;
    let owns = ent
        .items
        .iter()
        .any(|i| i.name == "game_minecraft" || i.name == "product_minecraft");
    if !owns {
        return Err(AuthError::NoGame);
    }

    // 5. Perfil
    let resp = http
        .get(format!("{}/minecraft/profile", e.minecraft))
        .bearer_auth(&mc.access_token)
        .send()
        .await?;
    if resp.status().as_u16() == 404 {
        return Err(AuthError::NoProfile);
    }
    if !resp.status().is_success() {
        return Err(server_error("Minecraft", resp.status()));
    }
    let profile: Profile = resp.json().await.map_err(|_| AuthError::InvalidResponse {
        service: "Minecraft",
    })?;

    Ok(MinecraftSession {
        access_token: mc.access_token,
        expires_at: now_secs() + mc.expires_in,
        uuid: hyphenate_uuid(&profile.id),
        name: profile.name,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hyphenates() {
        assert_eq!(
            hyphenate_uuid("de04255c6f033dd2a1c5f87c5629ba10"),
            "de04255c-6f03-3dd2-a1c5-f87c5629ba10"
        );
        assert_eq!(hyphenate_uuid("curto"), "curto");
    }
}
