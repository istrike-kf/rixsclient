//! Configuração do login Microsoft: client ID do Azure e endereços dos serviços.
//!
//! - O **client ID** vem da variável de build `RIXS_MSA_CLIENT_ID` (fica embutido no
//!   executável) e pode ser trocado em tempo de execução pela variável de ambiente de
//!   mesmo nome. Sem ele, o login Microsoft avisa que não está configurado.
//! - Cada **URL base** pode ser trocada (testes usam um servidor falso local). Por
//!   segurança, só valem endereços `https://` ou `http://` em loopback (127.0.0.1/localhost).

use std::time::Duration;

/// Nome da variável (de build e de ambiente) com o client ID do Azure.
pub const CLIENT_ID_VAR: &str = "RIXS_MSA_CLIENT_ID";

/// Escopo pedido à Microsoft.
pub const SCOPE: &str = "XboxLive.signin offline_access";

/// Endereços dos serviços usados no login.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Endpoints {
    /// OAuth da Microsoft (`.../consumers/oauth2/v2.0`): `authorize`, `token`, `devicecode`.
    pub oauth: String,
    /// Xbox Live (`/user/authenticate`).
    pub xbox_user: String,
    /// XSTS (`/xsts/authorize`).
    pub xsts: String,
    /// Serviços do Minecraft (`/authentication/login_with_xbox`, `/minecraft/profile`...).
    pub minecraft: String,
}

impl Default for Endpoints {
    fn default() -> Self {
        Self {
            oauth: "https://login.microsoftonline.com/consumers/oauth2/v2.0".into(),
            xbox_user: "https://user.auth.xboxlive.com".into(),
            xsts: "https://xsts.auth.xboxlive.com".into(),
            minecraft: "https://api.minecraftservices.com".into(),
        }
    }
}

impl Endpoints {
    /// Padrão, com as trocas das variáveis `RIXS_AUTH_OAUTH_URL`, `RIXS_AUTH_XBOX_URL`,
    /// `RIXS_AUTH_XSTS_URL` e `RIXS_AUTH_MINECRAFT_URL` (endereços inválidos são ignorados).
    #[must_use]
    pub fn from_env() -> Self {
        let mut e = Self::default();
        let pick = |var: &str, slot: &mut String| {
            if let Ok(v) = std::env::var(var) {
                match validate_base_url(&v) {
                    Ok(url) => *slot = url,
                    Err(why) => tracing::warn!("{var} ignorada: {why}"),
                }
            }
        };
        pick("RIXS_AUTH_OAUTH_URL", &mut e.oauth);
        pick("RIXS_AUTH_XBOX_URL", &mut e.xbox_user);
        pick("RIXS_AUTH_XSTS_URL", &mut e.xsts);
        pick("RIXS_AUTH_MINECRAFT_URL", &mut e.minecraft);
        e
    }
}

/// Confere uma URL base: `https://` em qualquer host, ou `http://` só em loopback.
/// Devolve a URL sem `/` no fim.
///
/// # Errors
/// Texto explicando o problema.
pub fn validate_base_url(raw: &str) -> Result<String, String> {
    let url = url::Url::parse(raw.trim()).map_err(|e| format!("URL inválida: {e}"))?;
    let loopback = matches!(url.host_str(), Some("127.0.0.1" | "localhost" | "[::1]"));
    match url.scheme() {
        "https" => {}
        "http" if loopback => {}
        _ => return Err("use https:// (http:// só em 127.0.0.1 ou localhost)".into()),
    }
    if url.query().is_some() || url.fragment().is_some() {
        return Err("a URL base não pode ter ?consulta nem #fragmento".into());
    }
    Ok(url.as_str().trim_end_matches('/').to_owned())
}

/// Confere o formato de um client ID do Azure (GUID: `xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx`).
#[must_use]
pub fn is_valid_client_id(id: &str) -> bool {
    let parts: Vec<&str> = id.split('-').collect();
    parts.len() == 5
        && parts
            .iter()
            .zip([8, 4, 4, 4, 12])
            .all(|(p, n)| p.len() == n && p.chars().all(|c| c.is_ascii_hexdigit()))
}

/// Client ID embutido na compilação (variável de build `RIXS_MSA_CLIENT_ID`).
#[must_use]
pub fn build_client_id() -> Option<&'static str> {
    option_env!("RIXS_MSA_CLIENT_ID").filter(|s| !s.trim().is_empty())
}

/// Tudo que o login Microsoft precisa.
#[derive(Debug, Clone)]
pub struct MsaConfig {
    /// Client ID do app no Microsoft Entra. `None` = login Microsoft indisponível.
    pub client_id: Option<String>,
    pub endpoints: Endpoints,
    /// Intervalo mínimo entre consultas do Device Code (a Microsoft pede pelo menos 5 s).
    pub device_poll_floor: Duration,
    /// Quanto tempo esperar o usuário terminar o login no navegador.
    pub browser_timeout: Duration,
    /// Renovar o token do Minecraft quando faltar menos que isto para expirar.
    pub renew_margin: Duration,
}

impl Default for MsaConfig {
    fn default() -> Self {
        Self {
            client_id: build_client_id().map(str::to_owned),
            endpoints: Endpoints::default(),
            device_poll_floor: Duration::from_secs(1),
            browser_timeout: Duration::from_secs(300),
            renew_margin: Duration::from_secs(600),
        }
    }
}

impl MsaConfig {
    /// Configuração de produção: client ID da build (ou da variável de ambiente) e
    /// endereços padrão (ou os das variáveis `RIXS_AUTH_*_URL`).
    #[must_use]
    pub fn from_env() -> Self {
        let runtime = std::env::var(CLIENT_ID_VAR)
            .ok()
            .map(|s| s.trim().to_owned())
            .filter(|s| !s.is_empty());
        Self {
            client_id: runtime.or_else(|| build_client_id().map(str::to_owned)),
            endpoints: Endpoints::from_env(),
            ..Self::default()
        }
    }

    /// Client ID pronto para uso.
    ///
    /// # Errors
    /// [`crate::AuthError::ClientIdMissing`] ou [`crate::AuthError::ClientIdInvalid`].
    pub fn require_client_id(&self) -> Result<&str, crate::AuthError> {
        match self.client_id.as_deref() {
            None => Err(crate::AuthError::ClientIdMissing),
            Some(id) if !is_valid_client_id(id) => Err(crate::AuthError::ClientIdInvalid),
            Some(id) => Ok(id),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_base_urls() {
        assert_eq!(
            validate_base_url("https://login.example.com/x/").unwrap(),
            "https://login.example.com/x"
        );
        assert!(validate_base_url("http://127.0.0.1:8080/mc").is_ok());
        assert!(validate_base_url("http://localhost:1").is_ok());
        assert!(validate_base_url("http://evil.example.com").is_err());
        assert!(validate_base_url("ftp://127.0.0.1").is_err());
        assert!(validate_base_url("https://a.com/?x=1").is_err());
        assert!(validate_base_url("lixo").is_err());
    }

    #[test]
    fn validates_client_ids() {
        assert!(is_valid_client_id("00000000-0000-4000-8000-0000000000ab"));
        assert!(!is_valid_client_id("00000000-0000-4000-8000-0000000000a"));
        assert!(!is_valid_client_id("zzzzzzzz-0000-4000-8000-0000000000ab"));
        assert!(!is_valid_client_id(""));
    }

    #[test]
    fn requires_client_id() {
        let mut c = MsaConfig {
            client_id: None,
            ..MsaConfig::default()
        };
        assert!(matches!(
            c.require_client_id(),
            Err(crate::AuthError::ClientIdMissing)
        ));
        c.client_id = Some("abc".into());
        assert!(matches!(
            c.require_client_id(),
            Err(crate::AuthError::ClientIdInvalid)
        ));
        c.client_id = Some("00000000-0000-4000-8000-0000000000ab".into());
        assert!(c.require_client_id().is_ok());
    }
}
