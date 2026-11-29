//! OAuth 2.0 da Microsoft: Authorization Code + PKCE, Device Code e renovação (refresh).

use crate::config::{MsaConfig, SCOPE};
use crate::error::AuthError;
use crate::i18n::Locale;
use crate::pkce::{LoopbackServer, Pkce, random_token};
use serde::Deserialize;
use std::fmt;
use std::time::Duration;

const SERVICE: &str = "Microsoft";

/// Tokens da Microsoft. O `access_token` só serve para o Xbox Live; o `refresh_token`
/// vai para o cofre do sistema.
#[derive(Clone, PartialEq, Eq, Deserialize)]
pub struct MsaTokens {
    pub access_token: String,
    pub refresh_token: String,
    /// Validade do `access_token`, em segundos.
    #[serde(default)]
    pub expires_in: u64,
}

impl fmt::Debug for MsaTokens {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("MsaTokens")
            .field("access_token", &"<oculto>")
            .field("refresh_token", &"<oculto>")
            .field("expires_in", &self.expires_in)
            .finish()
    }
}

#[derive(Deserialize)]
struct OAuthErrorBody {
    error: String,
}

/// Código para o login em outro aparelho (Device Code Flow).
#[derive(Clone, Deserialize)]
pub struct DeviceCode {
    device_code: String,
    /// Código que o usuário digita.
    pub user_code: String,
    /// Página onde digitar (normalmente `https://www.microsoft.com/link`).
    pub verification_uri: String,
    /// Validade do código, em segundos.
    pub expires_in: u64,
    /// Intervalo sugerido entre consultas, em segundos.
    #[serde(default = "default_interval")]
    pub interval: u64,
}

const fn default_interval() -> u64 {
    5
}

impl fmt::Debug for DeviceCode {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("DeviceCode")
            .field("device_code", &"<oculto>")
            .field("user_code", &self.user_code)
            .field("verification_uri", &self.verification_uri)
            .field("expires_in", &self.expires_in)
            .finish_non_exhaustive()
    }
}

/// Cliente OAuth.
#[derive(Debug, Clone)]
pub struct OAuth<'a> {
    pub http: &'a reqwest::Client,
    pub config: &'a MsaConfig,
}

impl OAuth<'_> {
    /// URL da página de login da Microsoft.
    ///
    /// # Errors
    /// Sem client ID configurado.
    pub fn authorize_url(
        &self,
        redirect_uri: &str,
        pkce: &Pkce,
        state: &str,
    ) -> Result<String, AuthError> {
        let client_id = self.config.require_client_id()?;
        let mut url = url::Url::parse(&format!("{}/authorize", self.config.endpoints.oauth))
            .map_err(|_| AuthError::InvalidResponse { service: SERVICE })?;
        url.query_pairs_mut()
            .append_pair("client_id", client_id)
            .append_pair("response_type", "code")
            .append_pair("redirect_uri", redirect_uri)
            .append_pair("response_mode", "query")
            .append_pair("scope", SCOPE)
            .append_pair("state", state)
            .append_pair("code_challenge", &pkce.challenge)
            .append_pair("code_challenge_method", "S256")
            .append_pair("prompt", "select_account");
        Ok(url.into())
    }

    /// Login pelo navegador (Authorization Code + PKCE com loopback).
    ///
    /// `open_browser` recebe a URL de login; se não conseguir abrir, a interface mostra o link.
    ///
    /// # Errors
    /// Cancelamento, tempo esgotado, rede ou resposta inválida.
    pub async fn login_with_browser(
        &self,
        locale: Locale,
        open_browser: impl FnOnce(&str),
    ) -> Result<MsaTokens, AuthError> {
        self.config.require_client_id()?;
        let server = LoopbackServer::bind().await?;
        let redirect_uri = server.redirect_uri();
        let pkce = Pkce::generate();
        let state = random_token(16);
        let url = self.authorize_url(&redirect_uri, &pkce, &state)?;
        open_browser(&url);
        let code = server
            .wait_for_code(&state, self.config.browser_timeout, locale)
            .await?;
        self.exchange_code(&code, &redirect_uri, &pkce).await
    }

    /// Troca o código de autorização pelos tokens.
    ///
    /// # Errors
    /// Rede, código inválido ou client ID recusado.
    pub async fn exchange_code(
        &self,
        code: &str,
        redirect_uri: &str,
        pkce: &Pkce,
    ) -> Result<MsaTokens, AuthError> {
        let client_id = self.config.require_client_id()?;
        let form = [
            ("client_id", client_id),
            ("grant_type", "authorization_code"),
            ("code", code),
            ("redirect_uri", redirect_uri),
            ("code_verifier", &pkce.verifier),
            ("scope", SCOPE),
        ];
        match self.token_request(&form).await? {
            TokenReply::Tokens(t) => Ok(t),
            TokenReply::Error(e) => Err(map_grant_error(&e, "")),
        }
    }

    /// Renova os tokens com o `refresh_token` (a Microsoft devolve um refresh novo).
    ///
    /// # Errors
    /// [`AuthError::SessionExpired`] se o refresh não valer mais.
    pub async fn refresh(&self, refresh_token: &str, name: &str) -> Result<MsaTokens, AuthError> {
        let client_id = self.config.require_client_id()?;
        let form = [
            ("client_id", client_id),
            ("grant_type", "refresh_token"),
            ("refresh_token", refresh_token),
            ("scope", SCOPE),
        ];
        match self.token_request(&form).await? {
            TokenReply::Tokens(t) => Ok(t),
            TokenReply::Error(e) => Err(map_grant_error(&e, name)),
        }
    }

    /// Pede um código para o login em outro aparelho.
    ///
    /// # Errors
    /// Rede ou client ID recusado.
    pub async fn start_device_code(&self) -> Result<DeviceCode, AuthError> {
        let client_id = self.config.require_client_id()?;
        let resp = self
            .http
            .post(format!("{}/devicecode", self.config.endpoints.oauth))
            .form(&[("client_id", client_id), ("scope", SCOPE)])
            .send()
            .await?;
        let status = resp.status();
        if status.is_success() {
            return resp
                .json()
                .await
                .map_err(|_| AuthError::InvalidResponse { service: SERVICE });
        }
        if status.as_u16() == 429 {
            return Err(AuthError::RateLimited);
        }
        match resp.json::<OAuthErrorBody>().await {
            Ok(e) => Err(map_grant_error(&e.error, "")),
            Err(_) => Err(AuthError::Server {
                service: SERVICE,
                status: status.as_u16(),
            }),
        }
    }

    /// Espera o usuário terminar o login no outro aparelho.
    ///
    /// # Errors
    /// [`AuthError::Cancelled`] (recusou), [`AuthError::DeviceCodeExpired`] ou rede.
    pub async fn poll_device_code(&self, device: &DeviceCode) -> Result<MsaTokens, AuthError> {
        let client_id = self.config.require_client_id()?;
        let deadline = tokio::time::Instant::now() + Duration::from_secs(device.expires_in);
        let mut interval = Duration::from_secs(device.interval).max(self.config.device_poll_floor);
        loop {
            if tokio::time::Instant::now() >= deadline {
                return Err(AuthError::DeviceCodeExpired);
            }
            tokio::time::sleep(interval).await;
            let form = [
                ("client_id", client_id),
                ("grant_type", "urn:ietf:params:oauth:grant-type:device_code"),
                ("device_code", device.device_code.as_str()),
            ];
            match self.token_request(&form).await? {
                TokenReply::Tokens(t) => return Ok(t),
                TokenReply::Error(e) => match e.as_str() {
                    "authorization_pending" => {}
                    "slow_down" => interval += Duration::from_secs(5),
                    "authorization_declined" => return Err(AuthError::Cancelled),
                    "expired_token" | "bad_verification_code" => {
                        return Err(AuthError::DeviceCodeExpired);
                    }
                    other => return Err(map_grant_error(other, "")),
                },
            }
        }
    }

    async fn token_request(&self, form: &[(&str, &str)]) -> Result<TokenReply, AuthError> {
        let resp = self
            .http
            .post(format!("{}/token", self.config.endpoints.oauth))
            .form(form)
            .send()
            .await?;
        let status = resp.status();
        if status.is_success() {
            return resp
                .json()
                .await
                .map(TokenReply::Tokens)
                .map_err(|_| AuthError::InvalidResponse { service: SERVICE });
        }
        if status.as_u16() == 429 {
            return Err(AuthError::RateLimited);
        }
        match resp.json::<OAuthErrorBody>().await {
            Ok(e) => Ok(TokenReply::Error(e.error)),
            Err(_) => Err(AuthError::Server {
                service: SERVICE,
                status: status.as_u16(),
            }),
        }
    }
}

enum TokenReply {
    Tokens(MsaTokens),
    Error(String),
}

fn map_grant_error(error: &str, name: &str) -> AuthError {
    match error {
        "invalid_grant" | "interaction_required" | "consent_required" => {
            AuthError::SessionExpired {
                name: name.to_owned(),
            }
        }
        "invalid_client" | "unauthorized_client" | "invalid_scope" => AuthError::ClientIdInvalid,
        "access_denied" | "authorization_declined" => AuthError::Cancelled,
        "temporarily_unavailable" => AuthError::Server {
            service: SERVICE,
            status: 503,
        },
        _ => AuthError::InvalidResponse { service: SERVICE },
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_authorize_url() {
        let config = MsaConfig {
            client_id: Some("00000000-0000-4000-8000-0000000000ab".into()),
            ..MsaConfig::default()
        };
        let http = reqwest::Client::new();
        let o = OAuth {
            http: &http,
            config: &config,
        };
        let pkce = Pkce::from_verifier("v".repeat(43));
        let url = o
            .authorize_url("http://127.0.0.1:5000", &pkce, "estado")
            .unwrap();
        let parsed = url::Url::parse(&url).unwrap();
        assert_eq!(
            parsed.as_str().split('?').next().unwrap(),
            "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize"
        );
        let q: std::collections::HashMap<_, _> = parsed.query_pairs().into_owned().collect();
        assert_eq!(q["scope"], "XboxLive.signin offline_access");
        assert_eq!(q["code_challenge_method"], "S256");
        assert_eq!(q["code_challenge"], pkce.challenge);
        assert_eq!(q["redirect_uri"], "http://127.0.0.1:5000");
        assert_eq!(q["state"], "estado");
        assert!(!url.contains(&pkce.verifier));
    }

    #[test]
    fn maps_grant_errors() {
        assert!(map_grant_error("invalid_grant", "Ana").needs_relogin());
        assert!(matches!(
            map_grant_error("unauthorized_client", ""),
            AuthError::ClientIdInvalid
        ));
        assert!(matches!(
            map_grant_error("access_denied", ""),
            AuthError::Cancelled
        ));
    }
}
