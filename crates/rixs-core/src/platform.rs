//! Sistema operacional e arquitetura, no vocabulário dos manifestos da Mojang.

use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

/// Sistema operacional como aparece nas regras da Mojang (`windows`, `osx`, `linux`).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum OsName {
    Windows,
    Osx,
    Linux,
}

impl OsName {
    /// Sistema atual.
    #[must_use]
    pub fn current() -> Self {
        match std::env::consts::OS {
            "windows" => Self::Windows,
            "macos" => Self::Osx,
            _ => Self::Linux,
        }
    }

    /// Nome usado nas regras (`os.name`).
    #[must_use]
    pub const fn rule_name(self) -> &'static str {
        match self {
            Self::Windows => "windows",
            Self::Osx => "osx",
            Self::Linux => "linux",
        }
    }

    /// Separador do classpath.
    #[must_use]
    pub const fn classpath_separator(self) -> &'static str {
        match self {
            Self::Windows => ";",
            _ => ":",
        }
    }
}

/// Arquitetura da CPU.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum Arch {
    X86_64,
    X86,
    Aarch64,
}

impl Arch {
    /// Arquitetura atual.
    #[must_use]
    pub fn current() -> Self {
        match std::env::consts::ARCH {
            "x86" => Self::X86,
            "aarch64" => Self::Aarch64,
            _ => Self::X86_64,
        }
    }

    /// Valor de `${arch}` nos classificadores antigos (`natives-windows-${arch}`).
    #[must_use]
    pub const fn bits(self) -> &'static str {
        match self {
            Self::X86 => "32",
            _ => "64",
        }
    }
}

/// Tudo o que as regras de um JSON de versão podem consultar.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Platform {
    pub os: OsName,
    pub arch: Arch,
    /// Versão do sistema (por exemplo `10.0` no Windows), comparada com `os.version` (regex).
    pub os_version: String,
    /// Recursos (`features`) ligados: `is_demo_user`, `has_custom_resolution`, `is_quick_play_*`...
    pub features: BTreeMap<String, bool>,
}

impl Platform {
    /// Plataforma da máquina atual, sem nenhum recurso ligado.
    #[must_use]
    pub fn current() -> Self {
        Self::new(OsName::current(), Arch::current())
    }

    #[must_use]
    pub fn new(os: OsName, arch: Arch) -> Self {
        Self {
            os,
            arch,
            os_version: String::new(),
            features: BTreeMap::new(),
        }
    }

    /// Liga ou desliga um recurso (`features`).
    #[must_use]
    pub fn with_feature(mut self, name: &str, enabled: bool) -> Self {
        self.features.insert(name.to_owned(), enabled);
        self
    }

    /// O recurso está ligado? Recursos ausentes contam como desligados.
    #[must_use]
    pub fn feature(&self, name: &str) -> bool {
        self.features.get(name).copied().unwrap_or(false)
    }
}
