//! Erros do login, cada um com uma chave de tradução em `shared/i18n` (`auth.error.*`).
//!
//! Nenhuma mensagem carrega token, código de autorização ou corpo de resposta.

use crate::i18n::{Locale, t};

/// Link para comprar o jogo.
pub const BUY_URL: &str = "https://www.minecraft.net/store/minecraft-java-bedrock-edition-pc";
/// Link para criar o nome de jogador.
pub const PROFILE_URL: &str = "https://www.minecraft.net/msaprofile/mygames/editprofile";
/// Link padrão para criar o perfil Xbox.
pub const XBOX_SIGNUP_URL: &str = "https://start.ui.xboxlive.com/CreateAccount";
/// Família Microsoft (contas de menor).
pub const FAMILY_URL: &str = "https://account.microsoft.com/family/";
/// Conta Xbox (termos e verificação de idade).
pub const XBOX_ACCOUNT_URL: &str = "https://account.xbox.com/";

/// O que um código `XErr` do XSTS significa.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum XstsReason {
    /// 2148916233: a conta Microsoft não tem perfil Xbox.
    NoXboxAccount,
    /// 2148916235: país sem Xbox Live.
    CountryNotSupported,
    /// 2148916236 e 2148916237: verificação de idade (Coreia do Sul).
    AdultVerification,
    /// 2148916238 (e 2148916229): conta de menor fora de uma Família Microsoft.
    ChildAccount,
    /// 2148916234: termos do Xbox não aceitos.
    TermsNotAccepted,
    /// 2148916227: conta suspensa.
    Banned,
    /// Qualquer outro código.
    Unknown,
}

impl XstsReason {
    /// Traduz o código numérico.
    #[must_use]
    pub const fn from_code(code: u64) -> Self {
        match code {
            2_148_916_233 => Self::NoXboxAccount,
            2_148_916_235 => Self::CountryNotSupported,
            2_148_916_236 | 2_148_916_237 => Self::AdultVerification,
            2_148_916_238 | 2_148_916_229 => Self::ChildAccount,
            2_148_916_234 => Self::TermsNotAccepted,
            2_148_916_227 => Self::Banned,
            _ => Self::Unknown,
        }
    }

    const fn key(self) -> &'static str {
        match self {
            Self::NoXboxAccount => "auth.error.xsts.noXbox",
            Self::CountryNotSupported => "auth.error.xsts.country",
            Self::AdultVerification => "auth.error.xsts.adultVerification",
            Self::ChildAccount => "auth.error.xsts.child",
            Self::TermsNotAccepted => "auth.error.xsts.terms",
            Self::Banned => "auth.error.xsts.banned",
            Self::Unknown => "auth.error.xsts.unknown",
        }
    }

    const fn default_link(self) -> Option<&'static str> {
        match self {
            Self::NoXboxAccount => Some(XBOX_SIGNUP_URL),
            Self::AdultVerification | Self::TermsNotAccepted => Some(XBOX_ACCOUNT_URL),
            Self::ChildAccount => Some(FAMILY_URL),
            _ => None,
        }
    }
}

/// Erros do login e da lista de contas.
#[derive(Debug, thiserror::Error)]
pub enum AuthError {
    #[error("{}", self.message(Locale::PtBr))]
    ClientIdMissing,
    #[error("{}", self.message(Locale::PtBr))]
    ClientIdInvalid,
    /// A Mojang ainda não liberou o client ID para a API do Minecraft.
    #[error("{}", self.message(Locale::PtBr))]
    NotApproved,
    #[error("{}", self.message(Locale::PtBr))]
    Network(#[source] reqwest::Error),
    #[error("{}", self.message(Locale::PtBr))]
    Server { service: &'static str, status: u16 },
    #[error("{}", self.message(Locale::PtBr))]
    InvalidResponse { service: &'static str },
    #[error("{}", self.message(Locale::PtBr))]
    RateLimited,
    #[error("{}", self.message(Locale::PtBr))]
    Cancelled,
    #[error("{}", self.message(Locale::PtBr))]
    Timeout,
    #[error("{}", self.message(Locale::PtBr))]
    DeviceCodeExpired,
    #[error("{}", self.message(Locale::PtBr))]
    Loopback(#[source] std::io::Error),
    /// O refresh token não vale mais: precisa entrar de novo.
    #[error("{}", self.message(Locale::PtBr))]
    SessionExpired { name: String },
    #[error("{}", self.message(Locale::PtBr))]
    Xsts {
        code: u64,
        reason: XstsReason,
        /// Link sugerido pelo próprio Xbox (só `https://`).
        redirect: Option<String>,
    },
    #[error("{}", self.message(Locale::PtBr))]
    NoGame,
    #[error("{}", self.message(Locale::PtBr))]
    NoProfile,
    #[error("{}", self.message(Locale::PtBr))]
    Vault(String),
    #[error("{}", self.message(Locale::PtBr))]
    Store(String),
    #[error("{}", self.message(Locale::PtBr))]
    AccountNotFound(String),
    #[error("{}", self.message(Locale::PtBr))]
    Ambiguous { name: String, ids: Vec<String> },
    #[error("{}", self.message(Locale::PtBr))]
    Nick(#[from] crate::offline::NickError),
}

impl AuthError {
    /// Erro do XSTS a partir do `XErr`.
    #[must_use]
    pub fn xsts(code: u64, redirect: Option<String>) -> Self {
        Self::Xsts {
            code,
            reason: XstsReason::from_code(code),
            redirect: redirect.filter(|r| r.starts_with("https://")),
        }
    }

    /// Chave de tradução (`auth.error.*`), útil para a interface.
    #[must_use]
    pub fn key(&self) -> &'static str {
        match self {
            Self::ClientIdMissing => "auth.error.clientIdMissing",
            Self::ClientIdInvalid => "auth.error.clientIdInvalid",
            Self::NotApproved => "auth.error.notApproved",
            Self::Network(_) => "auth.error.network",
            Self::Server { .. } => "auth.error.server",
            Self::InvalidResponse { .. } => "auth.error.invalidResponse",
            Self::RateLimited => "auth.error.rateLimited",
            Self::Cancelled => "auth.error.cancelled",
            Self::Timeout => "auth.error.timeout",
            Self::DeviceCodeExpired => "auth.error.deviceExpired",
            Self::Loopback(_) => "auth.error.loopback",
            Self::SessionExpired { .. } => "auth.error.sessionExpired",
            Self::Xsts { reason, .. } => reason.key(),
            Self::NoGame => "auth.error.noGame",
            Self::NoProfile => "auth.error.noProfile",
            Self::Vault(_) => "auth.error.vault",
            Self::Store(_) => "auth.error.store",
            Self::AccountNotFound(_) => "auth.error.accountNotFound",
            Self::Ambiguous { .. } => "auth.error.ambiguous",
            Self::Nick(_) => "auth.error.nick",
        }
    }

    /// Valores dos `{marcadores}` da mensagem.
    #[must_use]
    pub fn args(&self) -> Vec<(&'static str, String)> {
        match self {
            Self::Server { service, status } => {
                vec![
                    ("service", (*service).into()),
                    ("status", status.to_string()),
                ]
            }
            Self::InvalidResponse { service } => vec![("service", (*service).into())],
            Self::SessionExpired { name } | Self::AccountNotFound(name) => {
                vec![("name", name.clone())]
            }
            Self::Xsts {
                code,
                reason,
                redirect,
            } => {
                let link = redirect
                    .clone()
                    .or_else(|| reason.default_link().map(str::to_owned))
                    .unwrap_or_default();
                vec![("code", code.to_string()), ("link", link)]
            }
            Self::NoGame => vec![("link", BUY_URL.into())],
            Self::NoProfile => vec![("link", PROFILE_URL.into())],
            Self::Vault(d) | Self::Store(d) => vec![("detail", d.clone())],
            Self::Ambiguous { name, ids } => {
                vec![("name", name.clone()), ("ids", ids.join(", "))]
            }
            Self::Nick(e) => vec![("detail", e.to_string())],
            _ => Vec::new(),
        }
    }

    /// Mensagem para o usuário no idioma pedido.
    #[must_use]
    pub fn message(&self, locale: Locale) -> String {
        t(locale, self.key(), &self.args())
    }

    /// O usuário precisa entrar de novo (sessão expirada ou revogada).
    #[must_use]
    pub const fn needs_relogin(&self) -> bool {
        matches!(self, Self::SessionExpired { .. })
    }
}

impl From<reqwest::Error> for AuthError {
    fn from(e: reqwest::Error) -> Self {
        Self::Network(e.without_url())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn maps_xsts_codes() {
        assert_eq!(
            XstsReason::from_code(2_148_916_233),
            XstsReason::NoXboxAccount
        );
        assert_eq!(
            XstsReason::from_code(2_148_916_235),
            XstsReason::CountryNotSupported
        );
        assert_eq!(
            XstsReason::from_code(2_148_916_236),
            XstsReason::AdultVerification
        );
        assert_eq!(
            XstsReason::from_code(2_148_916_237),
            XstsReason::AdultVerification
        );
        assert_eq!(
            XstsReason::from_code(2_148_916_238),
            XstsReason::ChildAccount
        );
        assert_eq!(XstsReason::from_code(1), XstsReason::Unknown);
    }

    #[test]
    fn every_error_has_translation_in_every_language() {
        let samples = [
            AuthError::ClientIdMissing,
            AuthError::ClientIdInvalid,
            AuthError::NotApproved,
            AuthError::Server {
                service: "Xbox Live",
                status: 503,
            },
            AuthError::InvalidResponse { service: "XSTS" },
            AuthError::RateLimited,
            AuthError::Cancelled,
            AuthError::Timeout,
            AuthError::DeviceCodeExpired,
            AuthError::Loopback(std::io::Error::other("x")),
            AuthError::SessionExpired { name: "Ana".into() },
            AuthError::xsts(2_148_916_233, None),
            AuthError::xsts(2_148_916_235, None),
            AuthError::xsts(2_148_916_236, None),
            AuthError::xsts(2_148_916_238, None),
            AuthError::xsts(2_148_916_234, None),
            AuthError::xsts(2_148_916_227, None),
            AuthError::xsts(42, None),
            AuthError::NoGame,
            AuthError::NoProfile,
            AuthError::Vault("x".into()),
            AuthError::Store("x".into()),
            AuthError::AccountNotFound("x".into()),
            AuthError::Ambiguous {
                name: "x".into(),
                ids: vec!["a".into()],
            },
            AuthError::Nick(crate::offline::NickError::TooShort),
        ];
        for e in &samples {
            for l in Locale::ALL {
                let m = e.message(l);
                assert_ne!(m, e.key(), "{} sem tradução em {}", e.key(), l.tag());
                assert!(!m.contains('{'), "{}: marcador sobrando: {m}", l.tag());
            }
        }
    }

    #[test]
    fn xsts_message_uses_link() {
        let e = AuthError::xsts(2_148_916_233, Some("https://exemplo.xbox/criar".into()));
        assert!(
            e.message(Locale::PtBr)
                .contains("https://exemplo.xbox/criar")
        );
        let e = AuthError::xsts(2_148_916_233, Some("javascript:alert(1)".into()));
        assert!(e.message(Locale::PtBr).contains(XBOX_SIGNUP_URL));
        let e = AuthError::xsts(2_148_916_238, None);
        assert!(e.to_string().contains("Família Microsoft"));
        assert!(e.message(Locale::EsEs).contains("Familia Microsoft"));
    }
}
