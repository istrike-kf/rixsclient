//! Pastas de dados do Rixs Launcher (seção 2.13 do prompt).

use std::path::{Path, PathBuf};

/// Variável de ambiente que troca a pasta de dados (útil para testes e instalação portátil).
pub const DATA_DIR_ENV: &str = "RIXS_DATA_DIR";

/// Pasta de dados padrão do sistema:
/// Windows `%APPDATA%\.rixsclient`, macOS `~/Library/Application Support/RixsClient`,
/// Linux `$XDG_DATA_HOME/rixsclient` (ou `~/.local/share/rixsclient`).
#[must_use]
pub fn default_data_dir() -> PathBuf {
    if let Some(dir) = std::env::var_os(DATA_DIR_ENV).filter(|v| !v.is_empty()) {
        return PathBuf::from(dir);
    }
    let fallback = || PathBuf::from(".");
    if cfg!(target_os = "windows") {
        dirs::config_dir()
            .unwrap_or_else(fallback)
            .join(".rixsclient")
    } else if cfg!(target_os = "macos") {
        dirs::data_dir().unwrap_or_else(fallback).join("RixsClient")
    } else {
        dirs::data_dir().unwrap_or_else(fallback).join("rixsclient")
    }
}

/// Layout da pasta de dados. Bibliotecas, assets e runtimes são compartilhados entre perfis.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DataDirs {
    root: PathBuf,
}

impl DataDirs {
    #[must_use]
    pub fn new(root: impl Into<PathBuf>) -> Self {
        Self { root: root.into() }
    }

    /// Pasta padrão do sistema (ou `RIXS_DATA_DIR`).
    #[must_use]
    pub fn default_location() -> Self {
        Self::new(default_data_dir())
    }

    #[must_use]
    pub fn root(&self) -> &Path {
        &self.root
    }
    #[must_use]
    pub fn launcher_json(&self) -> PathBuf {
        self.root.join("launcher.json")
    }
    #[must_use]
    pub fn accounts_json(&self) -> PathBuf {
        self.root.join("accounts.json")
    }
    #[must_use]
    pub fn meta(&self) -> PathBuf {
        self.root.join("meta")
    }
    #[must_use]
    pub fn libraries(&self) -> PathBuf {
        self.root.join("libraries")
    }
    #[must_use]
    pub fn assets(&self) -> PathBuf {
        self.root.join("assets")
    }
    #[must_use]
    pub fn versions(&self) -> PathBuf {
        self.root.join("versions")
    }
    /// `versions/<id>/<id>.json`
    #[must_use]
    pub fn version_json(&self, id: &str) -> PathBuf {
        self.versions().join(id).join(format!("{id}.json"))
    }
    /// `versions/<id>/<id>.jar`
    #[must_use]
    pub fn version_jar(&self, id: &str) -> PathBuf {
        self.versions().join(id).join(format!("{id}.jar"))
    }
    #[must_use]
    pub fn runtimes(&self) -> PathBuf {
        self.root.join("runtimes")
    }
    #[must_use]
    pub fn rixs_builds(&self) -> PathBuf {
        self.root.join("rixsclient").join("builds")
    }
    #[must_use]
    pub fn instances(&self) -> PathBuf {
        self.root.join("instances")
    }
    #[must_use]
    pub fn global(&self) -> PathBuf {
        self.root.join("global")
    }
    #[must_use]
    pub fn skins(&self) -> PathBuf {
        self.root.join("skins")
    }
    #[must_use]
    pub fn cache(&self) -> PathBuf {
        self.root.join("cache")
    }
    #[must_use]
    pub fn logs(&self) -> PathBuf {
        self.root.join("logs")
    }
    /// Pasta temporária de natives de uma execução (`natives/<id-da-execução>`), apagada ao fechar o jogo.
    #[must_use]
    pub fn natives(&self, run_id: &str) -> PathBuf {
        self.root.join("natives").join(run_id)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn layout_matches_the_spec() {
        let d = DataDirs::new("/data");
        assert_eq!(
            d.version_json("1.8.9"),
            Path::new("/data/versions/1.8.9/1.8.9.json")
        );
        assert_eq!(
            d.version_jar("1.8.9"),
            Path::new("/data/versions/1.8.9/1.8.9.jar")
        );
        assert_eq!(d.rixs_builds(), Path::new("/data/rixsclient/builds"));
        assert_eq!(d.natives("abc"), Path::new("/data/natives/abc"));
    }

    #[test]
    fn default_dir_has_product_name() {
        if std::env::var_os(DATA_DIR_ENV).is_none() {
            let dir = default_data_dir().to_string_lossy().to_lowercase();
            assert!(dir.contains("rixsclient"), "{dir}");
        }
    }
}
