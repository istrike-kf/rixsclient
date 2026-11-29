//! Manifesto de versões da Mojang, com cache local para funcionar sem internet.

use crate::fsutil::write_atomic;
use serde::{Deserialize, Serialize};
use std::path::Path;

pub const VERSION_MANIFEST_URL: &str =
    "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct VersionManifest {
    pub latest: Latest,
    pub versions: Vec<ManifestEntry>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Latest {
    pub release: String,
    pub snapshot: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ManifestEntry {
    pub id: String,
    /// `release`, `snapshot`, `old_beta` ou `old_alpha`.
    #[serde(rename = "type")]
    pub kind: String,
    pub url: String,
    pub sha1: String,
    pub release_time: String,
}

/// De onde veio o manifesto.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Source {
    Network,
    /// Sem internet: usando a cópia salva.
    Cache,
}

#[derive(Debug, thiserror::Error)]
pub enum ManifestError {
    #[error("sem internet e sem cópia salva do manifesto de versões")]
    Unavailable(#[source] reqwest::Error),
    #[error("manifesto inválido: {0}")]
    Json(#[from] serde_json::Error),
    #[error("versão {0} não existe")]
    UnknownVersion(String),
}

impl VersionManifest {
    /// Busca o manifesto na internet e atualiza o cache; sem internet, usa o cache.
    ///
    /// # Errors
    /// Sem internet e sem cache, ou JSON inválido.
    pub async fn fetch(
        client: &reqwest::Client,
        cache_dir: &Path,
    ) -> Result<(Self, Source), ManifestError> {
        let cache = cache_dir.join("version_manifest_v2.json");
        let network = async {
            client
                .get(VERSION_MANIFEST_URL)
                .send()
                .await?
                .error_for_status()?
                .text()
                .await
        };
        match network.await {
            Ok(text) => {
                let manifest: Self = serde_json::from_str(&text)?;
                if let Err(e) = write_atomic(&cache, text.as_bytes()) {
                    tracing::warn!("não foi possível salvar o cache do manifesto: {e}");
                }
                Ok((manifest, Source::Network))
            }
            Err(net_err) => match std::fs::read_to_string(&cache) {
                Ok(text) => Ok((serde_json::from_str(&text)?, Source::Cache)),
                Err(_) => Err(ManifestError::Unavailable(net_err)),
            },
        }
    }

    /// Procura uma versão. Aceita `latest`/`release` e `snapshot` como atalhos.
    ///
    /// # Errors
    /// Se a versão não existir.
    pub fn find(&self, id: &str) -> Result<&ManifestEntry, ManifestError> {
        let id = match id {
            "latest" | "release" => self.latest.release.as_str(),
            "snapshot" => self.latest.snapshot.as_str(),
            other => other,
        };
        self.versions
            .iter()
            .find(|v| v.id == id)
            .ok_or_else(|| ManifestError::UnknownVersion(id.to_owned()))
    }

    /// Versões filtradas por tipo, na ordem do manifesto (mais nova primeiro).
    pub fn filter<'a>(&'a self, kinds: &'a [&str]) -> impl Iterator<Item = &'a ManifestEntry> {
        self.versions
            .iter()
            .filter(move |v| kinds.contains(&v.kind.as_str()))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample() -> VersionManifest {
        serde_json::from_str(
            r#"{"latest":{"release":"26.3","snapshot":"26.4-pre-2"},"versions":[
            {"id":"26.4-pre-2","type":"snapshot","url":"u","sha1":"s","time":"t","releaseTime":"r","complianceLevel":1},
            {"id":"26.3","type":"release","url":"u","sha1":"s","time":"t","releaseTime":"r","complianceLevel":1},
            {"id":"1.8.9","type":"release","url":"u","sha1":"s","time":"t","releaseTime":"r","complianceLevel":0}]}"#,
        )
        .unwrap()
    }

    #[test]
    fn finds_versions_and_aliases() {
        let m = sample();
        assert_eq!(m.find("1.8.9").unwrap().id, "1.8.9");
        assert_eq!(m.find("latest").unwrap().id, "26.3");
        assert_eq!(m.find("snapshot").unwrap().id, "26.4-pre-2");
        assert!(matches!(
            m.find("9.9"),
            Err(ManifestError::UnknownVersion(_))
        ));
        assert_eq!(m.filter(&["release"]).count(), 2);
    }

    #[tokio::test]
    async fn falls_back_to_cache_offline() {
        let dir = tempfile::tempdir().unwrap();
        std::fs::write(
            dir.path().join("version_manifest_v2.json"),
            serde_json::to_string(&sample()).unwrap(),
        )
        .unwrap();
        // Cliente que não consegue sair para a internet (proxy inexistente).
        let offline = reqwest::Client::builder()
            .proxy(reqwest::Proxy::all("http://127.0.0.1:9").unwrap())
            .build()
            .unwrap();
        let (m, source) = VersionManifest::fetch(&offline, dir.path()).await.unwrap();
        assert_eq!(source, Source::Cache);
        assert_eq!(m.latest.release, "26.3");
    }
}
