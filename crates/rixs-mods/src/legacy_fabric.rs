//! Legacy Fabric para a 1.8.9: busca a versão estável do loader na meta oficial e grava o
//! JSON de versão (que herda da 1.8.9) em `versions/<id>/<id>.json`.

use crate::ModsError;
use rixs_core::fsutil::write_atomic;
use rixs_core::paths::DataDirs;
use rixs_core::version::VersionJson;
use serde::Deserialize;

pub const META_URL: &str = "https://meta.legacyfabric.net";
pub const MINECRAFT_VERSION: &str = "1.8.9";

#[derive(Debug, Deserialize)]
struct LoaderEntry {
    loader: LoaderInfo,
}
#[derive(Debug, Deserialize)]
struct LoaderInfo {
    version: String,
    #[serde(default)]
    stable: bool,
}

/// Id da versão que o launcher abre (`fabric-loader-<loader>-1.8.9`).
#[must_use]
pub fn version_id(loader_version: &str) -> String {
    format!("fabric-loader-{loader_version}-{MINECRAFT_VERSION}")
}

/// Versões do loader disponíveis para a 1.8.9 (a mais nova primeiro), e qual é a estável recomendada.
///
/// # Errors
/// Rede ou resposta inválida.
pub async fn loader_versions(
    http: &reqwest::Client,
    meta: &str,
) -> Result<(Vec<String>, Option<String>), ModsError> {
    let resp = http
        .get(format!("{meta}/v2/versions/loader/{MINECRAFT_VERSION}"))
        .send()
        .await?;
    if !resp.status().is_success() {
        return Err(ModsError::Status {
            service: "Legacy Fabric",
            status: resp.status().as_u16(),
        });
    }
    let entries: Vec<LoaderEntry> = resp
        .json()
        .await
        .map_err(|_| ModsError::Json("Legacy Fabric"))?;
    let stable = entries
        .iter()
        .find(|e| e.loader.stable)
        .map(|e| e.loader.version.clone());
    Ok((
        entries.into_iter().map(|e| e.loader.version).collect(),
        stable,
    ))
}

/// Garante que o JSON de versão do Legacy Fabric exista e devolve o id para abrir.
/// Com `loader_version = None`, usa a versão estável mais nova.
///
/// # Errors
/// Rede, resposta inválida ou erro de disco.
pub async fn ensure_installed(
    http: &reqwest::Client,
    dirs: &DataDirs,
    meta: &str,
    loader_version: Option<&str>,
) -> Result<String, ModsError> {
    let loader = match loader_version {
        Some(v) => v.to_owned(),
        None => {
            let (all, stable) = loader_versions(http, meta).await?;
            stable
                .or_else(|| all.first().cloned())
                .ok_or(ModsError::Json("Legacy Fabric"))?
        }
    };
    let id = version_id(&loader);
    let path = dirs.version_json(&id);
    if path.is_file() {
        return Ok(id);
    }
    let resp = http
        .get(format!(
            "{meta}/v2/versions/loader/{MINECRAFT_VERSION}/{loader}/profile/json"
        ))
        .send()
        .await?;
    if !resp.status().is_success() {
        return Err(ModsError::Status {
            service: "Legacy Fabric",
            status: resp.status().as_u16(),
        });
    }
    let text = resp.text().await?;
    let parsed = VersionJson::from_json(&text).map_err(|_| ModsError::Json("Legacy Fabric"))?;
    if parsed.inherits_from.as_deref() != Some(MINECRAFT_VERSION) {
        return Err(ModsError::Invalid(
            "o Legacy Fabric devolveu uma versão que não é da 1.8.9".into(),
        ));
    }
    // Gravamos com o id esperado, mesmo que a meta mude o formato do nome no futuro.
    let mut value: serde_json::Value =
        serde_json::from_str(&text).map_err(|_| ModsError::Json("Legacy Fabric"))?;
    value["id"] = id.clone().into();
    write_atomic(
        &path,
        serde_json::to_string_pretty(&value)
            .map_err(|_| ModsError::Json("Legacy Fabric"))?
            .as_bytes(),
    )?;
    Ok(id)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_server::{Route, serve};

    fn fixture() -> String {
        std::fs::read_to_string(format!(
            "{}/../rixs-core/tests/fixtures/versions/legacy-fabric-loader-1.8.9.json",
            env!("CARGO_MANIFEST_DIR")
        ))
        .unwrap()
    }

    #[tokio::test]
    async fn installs_stable_loader() {
        let list = r#"[{"loader":{"version":"0.21.0-beta","stable":false}},{"loader":{"version":"0.20.1","stable":true}}]"#;
        let server = serve(vec![
            Route::get("/v2/versions/loader/1.8.9", 200, list),
            Route::get(
                "/v2/versions/loader/1.8.9/0.20.1/profile/json",
                200,
                &fixture(),
            ),
        ])
        .await;
        let dir = tempfile::tempdir().unwrap();
        let dirs = DataDirs::new(dir.path());
        let http = rixs_core::http::client();
        let id = ensure_installed(&http, &dirs, &server.base, None)
            .await
            .unwrap();
        assert_eq!(id, "fabric-loader-0.20.1-1.8.9");
        let saved =
            VersionJson::from_json(&std::fs::read_to_string(dirs.version_json(&id)).unwrap())
                .unwrap();
        assert_eq!(saved.inherits_from.as_deref(), Some("1.8.9"));
        // Segunda vez não chama a rede.
        let before = server.hits("/v2/versions/loader/1.8.9/0.20.1/profile/json");
        ensure_installed(&http, &dirs, &server.base, Some("0.20.1"))
            .await
            .unwrap();
        assert_eq!(
            server.hits("/v2/versions/loader/1.8.9/0.20.1/profile/json"),
            before
        );
    }

    #[tokio::test]
    async fn rejects_wrong_minecraft_version() {
        let bad = r#"{"id":"x","inheritsFrom":"1.12.2","libraries":[]}"#;
        let server = serve(vec![Route::get(
            "/v2/versions/loader/1.8.9/9.9/profile/json",
            200,
            bad,
        )])
        .await;
        let dir = tempfile::tempdir().unwrap();
        let err = ensure_installed(
            &rixs_core::http::client(),
            &DataDirs::new(dir.path()),
            &server.base,
            Some("9.9"),
        )
        .await
        .unwrap_err();
        assert!(matches!(err, ModsError::Invalid(_)));
    }
}
