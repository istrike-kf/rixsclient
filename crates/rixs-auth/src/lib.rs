//! Contas do Rixs Launcher.
//!
//! - Conta **Microsoft** (original): OAuth 2.0 (PKCE ou Device Code) + Xbox Live + XSTS +
//!   Minecraft, com o refresh token no cofre do sistema e renovação silenciosa.
//! - Conta **offline**: só um nick, com UUID igual ao do vanilla.

pub mod accounts;
pub mod config;
pub mod error;
pub mod i18n;
pub mod oauth;
pub mod offline;
pub mod pkce;
#[cfg(any(test, feature = "testing"))]
pub mod testing;
pub mod vault;
pub mod xbox;

pub use error::AuthError;

/// Tipos de conta suportados.
#[derive(Debug, Clone, Copy, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum AccountKind {
    /// Conta Microsoft com o jogo comprado.
    Microsoft,
    /// Conta offline: singleplayer, LAN e servidores `online-mode=false`.
    Offline,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn account_kind_serializes_lowercase() {
        assert_eq!(
            serde_json::to_string(&AccountKind::Offline).unwrap(),
            "\"offline\""
        );
        assert_eq!(
            serde_json::to_string(&AccountKind::Microsoft).unwrap(),
            "\"microsoft\""
        );
    }
}
