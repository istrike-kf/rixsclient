//! Textos traduzidos (pt-BR, en-US, es-ES) lidos de `shared/i18n`, os mesmos do launcher.
//!
//! Os arquivos entram no executável na compilação, então nunca faltam em tempo de execução.

use std::collections::HashMap;
use std::sync::OnceLock;

/// Idiomas suportados. `pt-BR` é o padrão.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Default)]
pub enum Locale {
    #[default]
    PtBr,
    EnUs,
    EsEs,
}

impl Locale {
    /// Todos os idiomas.
    pub const ALL: [Self; 3] = [Self::PtBr, Self::EnUs, Self::EsEs];

    /// Etiqueta BCP 47 (`pt-BR`...).
    #[must_use]
    pub const fn tag(self) -> &'static str {
        match self {
            Self::PtBr => "pt-BR",
            Self::EnUs => "en-US",
            Self::EsEs => "es-ES",
        }
    }

    /// Lê etiquetas como `pt-BR`, `pt_BR.UTF-8`, `en`, `es-AR`. Desconhecidas viram `None`.
    #[must_use]
    pub fn parse(tag: &str) -> Option<Self> {
        let lower = tag.trim().to_ascii_lowercase();
        match lower.get(..2)? {
            "pt" => Some(Self::PtBr),
            "en" => Some(Self::EnUs),
            "es" => Some(Self::EsEs),
            _ => None,
        }
    }

    /// Idioma escolhido nas configurações; senão o do sistema (`LC_ALL`, `LC_MESSAGES`, `LANG`);
    /// senão pt-BR.
    #[must_use]
    pub fn detect(preferred: Option<&str>) -> Self {
        preferred
            .and_then(Self::parse)
            .or_else(|| {
                ["LC_ALL", "LC_MESSAGES", "LANG"]
                    .iter()
                    .filter_map(|v| std::env::var(v).ok())
                    .find_map(|v| Self::parse(&v))
            })
            .unwrap_or_default()
    }

    fn source(self) -> &'static str {
        match self {
            Self::PtBr => include_str!("../../../shared/i18n/pt-BR.json"),
            Self::EnUs => include_str!("../../../shared/i18n/en-US.json"),
            Self::EsEs => include_str!("../../../shared/i18n/es-ES.json"),
        }
    }

    fn catalog(self) -> &'static HashMap<String, String> {
        static CATALOGS: OnceLock<[HashMap<String, String>; 3]> = OnceLock::new();
        let all = CATALOGS.get_or_init(|| {
            Self::ALL.map(|l| serde_json::from_str(l.source()).unwrap_or_default())
        });
        &all[self as usize]
    }
}

/// Traduz `key`, trocando cada `{nome}` pelo valor em `args`. Se faltar no idioma, usa o
/// pt-BR; se faltar até no pt-BR, devolve a própria chave.
#[must_use]
pub fn t(locale: Locale, key: &str, args: &[(&str, String)]) -> String {
    let template = locale
        .catalog()
        .get(key)
        .or_else(|| Locale::PtBr.catalog().get(key))
        .map_or(key, String::as_str);
    args.iter()
        .fold(template.to_owned(), |text, (name, value)| {
            text.replace(&format!("{{{name}}}"), value)
        })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_tags() {
        assert_eq!(Locale::parse("pt_BR.UTF-8"), Some(Locale::PtBr));
        assert_eq!(Locale::parse("en"), Some(Locale::EnUs));
        assert_eq!(Locale::parse("es-AR"), Some(Locale::EsEs));
        assert_eq!(Locale::parse("ja-JP"), None);
        assert_eq!(Locale::parse(""), None);
        assert_eq!(Locale::detect(Some("es-ES")), Locale::EsEs);
    }

    #[test]
    fn all_catalogs_load() {
        for l in Locale::ALL {
            assert!(l.catalog().len() > 10, "{}", l.tag());
        }
    }

    #[test]
    fn translates_with_args_and_fallback() {
        let text = t(
            Locale::EnUs,
            "auth.error.xsts.unknown",
            &[("code", "123".into())],
        );
        assert_eq!(
            text,
            "Xbox Live refused the sign-in (code 123). Try again later."
        );
        assert_eq!(t(Locale::EsEs, "nao.existe", &[]), "nao.existe");
        assert_eq!(t(Locale::PtBr, "common.play", &[]), "Jogar");
    }
}
