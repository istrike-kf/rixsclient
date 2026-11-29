//! Conta offline: só um nick, com UUID igual ao que o Minecraft vanilla gera.
//!
//! Funciona em singleplayer, LAN e servidores com `online-mode=false`.
//! Servidores premium recusam a entrada, e isso **não** é contornado.

use md5::{Digest, Md5};

/// Problemas com um nick.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum NickError {
    #[error("o nick precisa ter pelo menos 3 caracteres")]
    TooShort,
    #[error("o nick pode ter no máximo 16 caracteres")]
    TooLong,
    #[error("use só letras sem acento, números e _ (o caractere '{0}' não vale)")]
    InvalidChar(char),
}

/// Valida um nick: 3 a 16 caracteres, só `A-Z`, `a-z`, `0-9` e `_`.
///
/// # Errors
/// [`NickError`] explicando o problema em português.
pub fn validate_nick(nick: &str) -> Result<(), NickError> {
    if let Some(c) = nick
        .chars()
        .find(|c| !(c.is_ascii_alphanumeric() || *c == '_'))
    {
        return Err(NickError::InvalidChar(c));
    }
    match nick.len() {
        0..3 => Err(NickError::TooShort),
        17.. => Err(NickError::TooLong),
        _ => Ok(()),
    }
}

/// UUID offline igual ao do vanilla: `UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(UTF_8))`.
///
/// É um UUID versão 3 (MD5) **sem** namespace, por isso não usa `Uuid::new_v3`.
#[must_use]
pub fn offline_uuid(nick: &str) -> String {
    let mut bytes: [u8; 16] = Md5::digest(format!("OfflinePlayer:{nick}").as_bytes()).into();
    bytes[6] = (bytes[6] & 0x0f) | 0x30; // versão 3
    bytes[8] = (bytes[8] & 0x3f) | 0x80; // variante IETF
    let h = hex_lower(&bytes);
    format!(
        "{}-{}-{}-{}-{}",
        &h[0..8],
        &h[8..12],
        &h[12..16],
        &h[16..20],
        &h[20..32]
    )
}

fn hex_lower(bytes: &[u8]) -> String {
    use std::fmt::Write;
    bytes.iter().fold(String::with_capacity(32), |mut s, b| {
        let _ = write!(s, "{b:02x}");
        s
    })
}

/// Uma conta offline pronta para abrir o jogo.
#[derive(Debug, Clone, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
pub struct OfflineAccount {
    pub nick: String,
    pub uuid: String,
}

impl OfflineAccount {
    /// Cria a conta depois de validar o nick.
    ///
    /// # Errors
    /// Nick inválido.
    pub fn new(nick: &str) -> Result<Self, NickError> {
        validate_nick(nick)?;
        Ok(Self {
            nick: nick.to_owned(),
            uuid: offline_uuid(nick),
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn matches_vanilla_offline_uuids() {
        // Valores gerados pelo próprio Java: UUID.nameUUIDFromBytes("OfflinePlayer:<nick>".getBytes(UTF_8)).
        assert_eq!(
            offline_uuid("Notch"),
            "b50ad385-829d-3141-a216-7e7d7539ba7f"
        );
        assert_eq!(
            offline_uuid("Kevinho"),
            "de04255c-6f03-3dd2-a1c5-f87c5629ba10"
        );
        assert_ne!(offline_uuid("Kevinho"), offline_uuid("kevinho"));
        let u = offline_uuid("Steve");
        assert_eq!(u.len(), 36);
        assert_eq!(&u[14..15], "3");
    }

    #[test]
    fn validates_nicks() {
        assert!(validate_nick("Kevinho").is_ok());
        assert!(validate_nick("abc").is_ok());
        assert!(validate_nick("a_b_c_d_e_f_g_h1").is_ok());
        assert_eq!(validate_nick("ab"), Err(NickError::TooShort));
        assert_eq!(validate_nick("abcdefghijklmnopq"), Err(NickError::TooLong));
        assert_eq!(validate_nick("João"), Err(NickError::InvalidChar('ã')));
        assert_eq!(validate_nick("a b c"), Err(NickError::InvalidChar(' ')));
    }

    #[test]
    fn builds_account() {
        let acc = OfflineAccount::new("Kevinho").unwrap();
        assert_eq!(acc.uuid, offline_uuid("Kevinho"));
        assert!(OfflineAccount::new("x").is_err());
    }
}
