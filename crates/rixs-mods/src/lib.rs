//! Conteúdo do Rixs Launcher (escopo: Minecraft 1.8.9).
//!
//! - [`legacy_fabric`]: instala o Legacy Fabric (base dos mods do Rixs Client).
//! - [`optifine`]: fluxo guiado do OptiFine (o usuário baixa; nunca redistribuímos).
//! - [`rixs_client`]: versão do perfil Rixs (LaunchWrapper + OptiFine + mod do Rixs Client).
//! - [`modrinth`]: busca, versões, dependências e identificação por hash.
//! - [`content`]: mods e resource packs de cada perfil.
//! - [`mrpack`]: importação de modpacks do Modrinth.

pub mod content;
pub mod legacy_fabric;
pub mod modrinth;
pub mod mrpack;
pub mod optifine;
pub mod rixs_client;
#[cfg(test)]
pub(crate) mod test_server;

/// Mod loaders suportados pelos perfis.
#[derive(Debug, Clone, Copy, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum Loader {
    Vanilla,
    LegacyFabric,
    #[serde(rename = "optifine")]
    OptiFine,
}

impl Loader {
    /// Lê o nome usado nos perfis (`vanilla`, `legacy-fabric`, `optifine`).
    #[must_use]
    pub fn parse(name: &str) -> Option<Self> {
        match name {
            "vanilla" => Some(Self::Vanilla),
            "legacy-fabric" => Some(Self::LegacyFabric),
            "optifine" => Some(Self::OptiFine),
            _ => None,
        }
    }
}

/// Erros de conteúdo.
#[derive(Debug, thiserror::Error)]
pub enum ModsError {
    #[error("erro de rede: {0}")]
    Http(#[from] reqwest::Error),
    #[error("o serviço {service} respondeu {status}")]
    Status { service: &'static str, status: u16 },
    #[error("resposta inválida de {0}")]
    Json(&'static str),
    #[error("erro de disco: {0}")]
    Io(#[from] std::io::Error),
    #[error("arquivo compactado inválido: {0}")]
    Zip(String),
    #[error(transparent)]
    Download(#[from] rixs_core::download::DownloadError),
    #[error("{0}")]
    Invalid(String),
    #[error("não há versão de {project} para Minecraft 1.8.9 com {loader}")]
    NoCompatibleVersion { project: String, loader: String },
    #[error("{0} não é compatível com o que já está instalado ({1})")]
    Incompatible(String, String),
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn loader_names() {
        assert_eq!(
            serde_json::to_string(&Loader::LegacyFabric).unwrap(),
            "\"legacy-fabric\""
        );
        assert_eq!(
            serde_json::to_string(&Loader::OptiFine).unwrap(),
            "\"optifine\""
        );
        assert_eq!(Loader::parse("legacy-fabric"), Some(Loader::LegacyFabric));
        assert_eq!(Loader::parse("forge"), None);
    }
}
