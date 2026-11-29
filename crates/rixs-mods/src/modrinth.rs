//! API v2 do Modrinth (sem chave). Sempre filtrado para Minecraft 1.8.9.

use crate::ModsError;
use serde::{Deserialize, Serialize};
use std::collections::HashMap;

pub const API_URL: &str = "https://api.modrinth.com/v2";
pub const GAME_VERSION: &str = "1.8.9";
/// Nome do loader do Legacy Fabric no Modrinth.
pub const LOADER: &str = "legacy-fabric";

/// Tipo de projeto.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum ProjectKind {
    Mod,
    #[serde(rename = "resourcepack")]
    ResourcePack,
    Modpack,
}

impl ProjectKind {
    #[must_use]
    pub const fn api_name(self) -> &'static str {
        match self {
            Self::Mod => "mod",
            Self::ResourcePack => "resourcepack",
            Self::Modpack => "modpack",
        }
    }
}

/// Ordenação da busca.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
#[serde(rename_all = "lowercase")]
pub enum SortBy {
    #[default]
    Relevance,
    Downloads,
    Updated,
    Newest,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SearchQuery {
    pub query: String,
    pub kind: ProjectKind,
    #[serde(default)]
    pub category: Option<String>,
    #[serde(default)]
    pub sort: SortBy,
    #[serde(default)]
    pub offset: u32,
    #[serde(default = "default_limit")]
    pub limit: u32,
}

const fn default_limit() -> u32 {
    20
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SearchHit {
    pub project_id: String,
    pub slug: String,
    pub title: String,
    pub description: String,
    pub project_type: String,
    #[serde(default)]
    pub icon_url: Option<String>,
    pub downloads: u64,
    #[serde(default)]
    pub categories: Vec<String>,
    #[serde(default)]
    pub author: String,
    #[serde(default)]
    pub date_modified: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SearchResults {
    pub hits: Vec<SearchHit>,
    pub offset: u32,
    pub limit: u32,
    pub total_hits: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GalleryImage {
    pub url: String,
    #[serde(default)]
    pub title: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct License {
    pub id: String,
    #[serde(default)]
    pub name: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Project {
    pub id: String,
    pub slug: String,
    pub title: String,
    pub description: String,
    /// Texto em Markdown (mostrado como texto simples sanitizado).
    #[serde(default)]
    pub body: String,
    pub project_type: String,
    #[serde(default)]
    pub icon_url: Option<String>,
    pub downloads: u64,
    #[serde(default)]
    pub gallery: Vec<GalleryImage>,
    #[serde(default)]
    pub license: Option<License>,
    #[serde(default)]
    pub source_url: Option<String>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum DependencyType {
    Required,
    Optional,
    Incompatible,
    Embedded,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Dependency {
    #[serde(default)]
    pub version_id: Option<String>,
    #[serde(default)]
    pub project_id: Option<String>,
    #[serde(default)]
    pub file_name: Option<String>,
    pub dependency_type: DependencyType,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Hashes {
    pub sha1: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct VersionFile {
    pub hashes: Hashes,
    pub url: String,
    pub filename: String,
    #[serde(default)]
    pub primary: bool,
    pub size: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Version {
    pub id: String,
    pub project_id: String,
    pub name: String,
    pub version_number: String,
    #[serde(default)]
    pub changelog: Option<String>,
    #[serde(default)]
    pub game_versions: Vec<String>,
    #[serde(default)]
    pub loaders: Vec<String>,
    #[serde(default)]
    pub dependencies: Vec<Dependency>,
    pub date_published: String,
    pub files: Vec<VersionFile>,
}

impl Version {
    /// Arquivo principal da versão.
    #[must_use]
    pub fn primary_file(&self) -> Option<&VersionFile> {
        self.files
            .iter()
            .find(|f| f.primary)
            .or_else(|| self.files.first())
    }
}

/// Cliente da API.
#[derive(Debug, Clone)]
pub struct Modrinth {
    pub http: reqwest::Client,
    pub base: String,
}

impl Default for Modrinth {
    fn default() -> Self {
        Self {
            http: rixs_core::http::client(),
            base: API_URL.into(),
        }
    }
}

impl Modrinth {
    #[must_use]
    pub fn with_base(base: &str) -> Self {
        Self {
            base: base.trim_end_matches('/').to_owned(),
            ..Self::default()
        }
    }

    async fn get_json<T: serde::de::DeserializeOwned>(
        &self,
        url: reqwest::Url,
    ) -> Result<T, ModsError> {
        let resp = self.http.get(url).send().await?;
        if !resp.status().is_success() {
            return Err(ModsError::Status {
                service: "Modrinth",
                status: resp.status().as_u16(),
            });
        }
        resp.json().await.map_err(|_| ModsError::Json("Modrinth"))
    }

    fn url(&self, path: &str) -> Result<reqwest::Url, ModsError> {
        reqwest::Url::parse(&format!("{}{path}", self.base))
            .map_err(|_| ModsError::Json("Modrinth"))
    }

    /// Facetas da busca: sempre 1.8.9; mods só com Legacy Fabric.
    #[must_use]
    pub fn facets(q: &SearchQuery) -> String {
        let mut groups: Vec<Vec<String>> = vec![
            vec![format!("versions:{GAME_VERSION}")],
            vec![format!("project_type:{}", q.kind.api_name())],
        ];
        if matches!(q.kind, ProjectKind::Mod | ProjectKind::Modpack) {
            groups.push(vec![format!("categories:{LOADER}")]);
        }
        if let Some(c) = q.category.as_ref().filter(|c| !c.is_empty()) {
            groups.push(vec![format!("categories:{c}")]);
        }
        serde_json::to_string(&groups).unwrap_or_default()
    }

    /// Busca projetos.
    ///
    /// # Errors
    /// Rede ou resposta inválida.
    pub async fn search(&self, q: &SearchQuery) -> Result<SearchResults, ModsError> {
        let mut url = self.url("/search")?;
        let index = match q.sort {
            SortBy::Relevance => "relevance",
            SortBy::Downloads => "downloads",
            SortBy::Updated => "updated",
            SortBy::Newest => "newest",
        };
        url.query_pairs_mut()
            .append_pair("query", q.query.trim())
            .append_pair("facets", &Self::facets(q))
            .append_pair("index", index)
            .append_pair("offset", &q.offset.to_string())
            .append_pair("limit", &q.limit.clamp(1, 100).to_string());
        self.get_json(url).await
    }

    /// # Errors
    /// Rede, projeto inexistente ou resposta inválida.
    pub async fn project(&self, id: &str) -> Result<Project, ModsError> {
        self.get_json(self.url(&format!("/project/{}", urlencode(id)))?)
            .await
    }

    /// Vários projetos de uma vez (para mostrar nomes e ícones).
    ///
    /// # Errors
    /// Rede ou resposta inválida.
    pub async fn projects(&self, ids: &[String]) -> Result<Vec<Project>, ModsError> {
        if ids.is_empty() {
            return Ok(Vec::new());
        }
        let mut url = self.url("/projects")?;
        url.query_pairs_mut()
            .append_pair("ids", &serde_json::to_string(ids).unwrap_or_default());
        self.get_json(url).await
    }

    /// Versões de um projeto compatíveis com a 1.8.9 (mais nova primeiro).
    ///
    /// # Errors
    /// Rede ou resposta inválida.
    pub async fn versions(
        &self,
        project: &str,
        kind: ProjectKind,
    ) -> Result<Vec<Version>, ModsError> {
        let mut url = self.url(&format!("/project/{}/version", urlencode(project)))?;
        url.query_pairs_mut()
            .append_pair("game_versions", &format!("[\"{GAME_VERSION}\"]"));
        if kind == ProjectKind::Mod {
            url.query_pairs_mut()
                .append_pair("loaders", &format!("[\"{LOADER}\"]"));
        }
        self.get_json(url).await
    }

    /// # Errors
    /// Rede ou resposta inválida.
    pub async fn version(&self, id: &str) -> Result<Version, ModsError> {
        self.get_json(self.url(&format!("/version/{}", urlencode(id)))?)
            .await
    }

    /// Identifica arquivos pelo SHA-1. Arquivos desconhecidos não aparecem no resultado.
    ///
    /// # Errors
    /// Rede ou resposta inválida.
    pub async fn versions_by_hash(
        &self,
        sha1s: &[String],
    ) -> Result<HashMap<String, Version>, ModsError> {
        if sha1s.is_empty() {
            return Ok(HashMap::new());
        }
        let resp = self
            .http
            .post(self.url("/version_files")?)
            .json(&serde_json::json!({ "hashes": sha1s, "algorithm": "sha1" }))
            .send()
            .await?;
        if !resp.status().is_success() {
            return Err(ModsError::Status {
                service: "Modrinth",
                status: resp.status().as_u16(),
            });
        }
        resp.json().await.map_err(|_| ModsError::Json("Modrinth"))
    }

    /// Versão mais nova disponível (1.8.9) para cada arquivo, pelo SHA-1.
    ///
    /// # Errors
    /// Rede ou resposta inválida.
    pub async fn latest_by_hash(
        &self,
        sha1s: &[String],
        kind: ProjectKind,
    ) -> Result<HashMap<String, Version>, ModsError> {
        if sha1s.is_empty() {
            return Ok(HashMap::new());
        }
        let mut body = serde_json::json!({ "hashes": sha1s, "algorithm": "sha1", "game_versions": [GAME_VERSION] });
        if kind == ProjectKind::Mod {
            body["loaders"] = serde_json::json!([LOADER]);
        }
        let resp = self
            .http
            .post(self.url("/version_files/update")?)
            .json(&body)
            .send()
            .await?;
        if !resp.status().is_success() {
            return Err(ModsError::Status {
                service: "Modrinth",
                status: resp.status().as_u16(),
            });
        }
        resp.json().await.map_err(|_| ModsError::Json("Modrinth"))
    }
}

fn urlencode(s: &str) -> String {
    url::form_urlencoded::byte_serialize(s.as_bytes()).collect()
}

#[cfg(test)]
pub(crate) mod tests {
    use super::*;
    use crate::test_server::{Route, serve};

    pub(crate) fn fixture(name: &str) -> String {
        std::fs::read_to_string(format!(
            "{}/tests/fixtures/modrinth/{name}",
            env!("CARGO_MANIFEST_DIR")
        ))
        .unwrap()
    }

    #[test]
    fn facets_always_restrict_to_1_8_9() {
        let q = SearchQuery {
            query: "hud".into(),
            kind: ProjectKind::Mod,
            category: Some("utility".into()),
            sort: SortBy::Downloads,
            offset: 0,
            limit: 20,
        };
        assert_eq!(
            Modrinth::facets(&q),
            r#"[["versions:1.8.9"],["project_type:mod"],["categories:legacy-fabric"],["categories:utility"]]"#
        );
        let rp = SearchQuery {
            kind: ProjectKind::ResourcePack,
            category: None,
            ..q
        };
        assert_eq!(
            Modrinth::facets(&rp),
            r#"[["versions:1.8.9"],["project_type:resourcepack"]]"#
        );
    }

    #[tokio::test]
    async fn parses_real_responses() {
        let server = serve(vec![
            Route::get("/search", 200, &fixture("search.json")),
            Route::get("/project/p2rxzX0q", 200, &fixture("project.json")),
            Route::get(
                "/project/p2rxzX0q/version",
                200,
                &fixture("versions-axolotl.json"),
            ),
        ])
        .await;
        let m = Modrinth::with_base(&server.base);
        let q = SearchQuery {
            query: String::new(),
            kind: ProjectKind::Mod,
            category: None,
            sort: SortBy::Relevance,
            offset: 0,
            limit: 5,
        };
        let results = m.search(&q).await.unwrap();
        assert_eq!(results.hits.len(), 5);
        assert!(results.hits.iter().any(|h| h.slug == "axolotlclient"));
        let p = m.project("p2rxzX0q").await.unwrap();
        assert_eq!(p.slug, "axolotlclient");
        let versions = m.versions("p2rxzX0q", ProjectKind::Mod).await.unwrap();
        assert_eq!(versions[0].version_number, "3.0.6+1.8.9");
        assert_eq!(
            versions[0].primary_file().unwrap().filename,
            "AxolotlClient-3.0.6+1.8.9.jar"
        );
        assert_eq!(
            versions[0].dependencies[0].dependency_type,
            DependencyType::Required
        );
    }

    #[tokio::test]
    async fn api_errors_are_reported() {
        let server = serve(vec![Route::get("/project/nada", 404, "{}")]).await;
        let err = Modrinth::with_base(&server.base)
            .project("nada")
            .await
            .unwrap_err();
        assert!(matches!(err, ModsError::Status { status: 404, .. }));
    }

    /// Teste contra o Modrinth de verdade (rede). Rode com `cargo test -- --ignored`.
    #[tokio::test]
    #[ignore = "usa a internet"]
    async fn real_modrinth_search() {
        let q = SearchQuery {
            query: "hud".into(),
            kind: ProjectKind::Mod,
            category: None,
            sort: SortBy::Downloads,
            offset: 0,
            limit: 5,
        };
        let r = Modrinth::default().search(&q).await.unwrap();
        assert!(!r.hits.is_empty());
    }
}
