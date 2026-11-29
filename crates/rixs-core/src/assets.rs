//! Assets do jogo (sons, traduções, texturas extras): índice + objetos por hash.

use crate::download::DownloadTask;
use serde::Deserialize;
use std::collections::BTreeMap;
use std::path::{Path, PathBuf};

pub const RESOURCES_URL: &str = "https://resources.download.minecraft.net";

#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
pub struct AssetIndex {
    pub objects: BTreeMap<String, AssetObject>,
    /// Versões antigas (pre-1.6): copiar os objetos para `<pasta do jogo>/resources/`.
    #[serde(default)]
    pub map_to_resources: bool,
    /// Versões antigas (legacy): copiar para `assets/virtual/legacy/`.
    #[serde(default, rename = "virtual")]
    pub is_virtual: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
pub struct AssetObject {
    pub hash: String,
    pub size: u64,
}

impl AssetObject {
    /// `ab/abcdef...`
    #[must_use]
    pub fn relative_path(&self) -> String {
        format!("{}/{}", &self.hash[..2], self.hash)
    }
}

impl AssetIndex {
    /// Tarefas de download dos objetos (`assets/objects/<2 primeiros>/<hash>`).
    #[must_use]
    pub fn download_tasks(&self, assets_dir: &Path) -> Vec<DownloadTask> {
        let mut seen = std::collections::HashSet::new();
        self.objects
            .values()
            .filter(|o| seen.insert(o.hash.clone()))
            .map(|o| DownloadTask {
                url: format!("{RESOURCES_URL}/{}", o.relative_path()),
                dest: assets_dir.join("objects").join(o.relative_path()),
                sha1: Some(o.hash.clone()),
                size: Some(o.size),
            })
            .collect()
    }

    /// Para versões antigas, copia os objetos para os nomes de verdade e devolve a pasta usada
    /// em `${game_assets}`. Para versões novas, devolve `assets/`.
    ///
    /// # Errors
    /// Erros de E/S ao copiar.
    pub fn materialize(
        &self,
        index_id: &str,
        assets_dir: &Path,
        game_dir: &Path,
    ) -> std::io::Result<PathBuf> {
        let target = if self.map_to_resources {
            game_dir.join("resources")
        } else if self.is_virtual {
            assets_dir.join("virtual").join(index_id)
        } else {
            return Ok(assets_dir.to_path_buf());
        };
        for (name, object) in &self.objects {
            let dest = target.join(name);
            let src = assets_dir.join("objects").join(object.relative_path());
            let up_to_date = std::fs::metadata(&dest).is_ok_and(|m| m.len() == object.size);
            if !up_to_date {
                if let Some(parent) = dest.parent() {
                    std::fs::create_dir_all(parent)?;
                }
                std::fs::copy(&src, &dest)?;
            }
        }
        Ok(target)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const LEGACY: &str = r#"{"virtual":true,"objects":{
        "sounds/a.ogg":{"hash":"aaaa1111aaaa1111aaaa1111aaaa1111aaaa1111","size":3},
        "sounds/b.ogg":{"hash":"aaaa1111aaaa1111aaaa1111aaaa1111aaaa1111","size":3}}}"#;

    #[test]
    fn tasks_are_unique_by_hash() {
        let index: AssetIndex = serde_json::from_str(LEGACY).unwrap();
        let tasks = index.download_tasks(Path::new("/a"));
        assert_eq!(tasks.len(), 1);
        assert_eq!(
            tasks[0].url,
            format!("{RESOURCES_URL}/aa/aaaa1111aaaa1111aaaa1111aaaa1111aaaa1111")
        );
        assert_eq!(
            tasks[0].dest,
            Path::new("/a/objects/aa/aaaa1111aaaa1111aaaa1111aaaa1111aaaa1111")
        );
    }

    #[test]
    fn virtual_assets_are_copied() {
        let dir = tempfile::tempdir().unwrap();
        let assets = dir.path().join("assets");
        let obj = assets.join("objects/aa/aaaa1111aaaa1111aaaa1111aaaa1111aaaa1111");
        std::fs::create_dir_all(obj.parent().unwrap()).unwrap();
        std::fs::write(&obj, b"ogg").unwrap();
        let index: AssetIndex = serde_json::from_str(LEGACY).unwrap();
        let root = index.materialize("legacy", &assets, dir.path()).unwrap();
        assert_eq!(root, assets.join("virtual/legacy"));
        assert_eq!(std::fs::read(root.join("sounds/b.ogg")).unwrap(), b"ogg");
    }

    #[test]
    fn modern_assets_stay_in_place() {
        let index: AssetIndex = serde_json::from_str(r#"{"objects":{}}"#).unwrap();
        let root = index
            .materialize("29", Path::new("/a"), Path::new("/g"))
            .unwrap();
        assert_eq!(root, Path::new("/a"));
    }
}
