//! Contas do Rixs Launcher.
//!
//! - Conta **Microsoft** (original): OAuth 2.0 + Xbox Live + XSTS + Minecraft (Fase 2).
//! - Conta **offline**: só um nick, com UUID igual ao do vanilla (Fase 1).

pub mod offline;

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
