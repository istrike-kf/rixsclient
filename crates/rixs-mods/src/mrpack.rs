//! Importa modpacks do Modrinth (`.mrpack`) para um perfil novo. Só aceita packs da 1.8.9.

use crate::ModsError;
use rixs_core::download::{DownloadOptions, DownloadTask, download_all};
use rixs_core::profiles::{Profile, ProfileStore};
use serde::Deserialize;
use std::collections::HashMap;
use std::io::Read;
use std::path::{Component, Path, PathBuf};

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct Index {
    format_version: u32,
    game: String,
    name: String,
    #[serde(default)]
    files: Vec<PackFile>,
    dependencies: HashMap<String, String>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
struct PackFile {
    path: String,
    hashes: HashMap<String, String>,
    #[serde(default)]
    env: Option<HashMap<String, String>>,
    downloads: Vec<String>,
    file_size: u64,
}

/// Caminho relativo seguro dentro da pasta do perfil (sem `..` nem caminho absoluto).
fn safe_relative(path: &str) -> Result<PathBuf, ModsError> {
    let p = Path::new(path);
    let ok = !path.is_empty()
        && p.components().all(|c| matches!(c, Component::Normal(_)))
        && !path.contains('\\');
    if ok {
        Ok(p.to_path_buf())
    } else {
        Err(ModsError::Invalid(format!(
            "caminho perigoso no modpack: {path}"
        )))
    }
}

/// Downloads só de endereços HTTPS conhecidos do Modrinth e do GitHub (regra da lista de domínios).
fn allowed_url(url: &str) -> bool {
    let Ok(u) = url::Url::parse(url) else {
        return false;
    };
    u.scheme() == "https"
        && matches!(
            u.host_str(),
            Some("cdn.modrinth.com" | "github.com" | "raw.githubusercontent.com" | "gitlab.com")
        )
}

/// Resultado da leitura de um `.mrpack`, antes de baixar.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PackInfo {
    pub name: String,
    pub loader_version: Option<String>,
    pub file_count: usize,
}

/// Lê e valida o índice.
///
/// # Errors
/// Arquivo inválido ou pack de outra versão do jogo.
pub fn inspect(path: &Path) -> Result<PackInfo, ModsError> {
    let (index, _) = read_index(path)?;
    Ok(PackInfo {
        name: index.name.clone(),
        loader_version: index.dependencies.get("fabric-loader").cloned(),
        file_count: index.files.len(),
    })
}

fn read_index(path: &Path) -> Result<(Index, zip::ZipArchive<std::fs::File>), ModsError> {
    let mut zip = zip::ZipArchive::new(std::fs::File::open(path)?)
        .map_err(|e| ModsError::Zip(e.to_string()))?;
    let mut text = String::new();
    zip.by_name("modrinth.index.json")
        .map_err(|_| ModsError::Invalid("isto não é um modpack do Modrinth (.mrpack)".into()))?
        .read_to_string(&mut text)?;
    let index: Index =
        serde_json::from_str(&text).map_err(|_| ModsError::Json("modrinth.index.json"))?;
    if index.format_version != 1 || index.game != "minecraft" {
        return Err(ModsError::Invalid(
            "formato de modpack não suportado".into(),
        ));
    }
    let mc = index
        .dependencies
        .get("minecraft")
        .map_or("?", String::as_str);
    if mc != "1.8.9" {
        return Err(ModsError::Invalid(format!(
            "este modpack é para o Minecraft {mc}; o Rixs Client é só para a 1.8.9"
        )));
    }
    if let Some(other) = index
        .dependencies
        .keys()
        .find(|k| !matches!(k.as_str(), "minecraft" | "fabric-loader"))
    {
        return Err(ModsError::Invalid(format!(
            "este modpack usa {other}, que não é suportado"
        )));
    }
    Ok((index, zip))
}

/// Cria um perfil novo com o conteúdo do modpack.
///
/// # Errors
/// Pack inválido, caminho perigoso, download (hash errado) ou disco.
pub async fn import(
    path: &Path,
    store: &ProfileStore,
    template: Profile,
    http: &reqwest::Client,
    options: &DownloadOptions,
) -> Result<Profile, ModsError> {
    let (index, mut zip) = read_index(path)?;
    // Valida tudo antes de criar o perfil.
    let mut planned = Vec::new();
    for f in &index.files {
        if f.env
            .as_ref()
            .and_then(|e| e.get("client"))
            .is_some_and(|c| c == "unsupported")
        {
            continue;
        }
        let rel = safe_relative(&f.path)?;
        let url = f
            .downloads
            .iter()
            .find(|u| allowed_url(u))
            .ok_or_else(|| {
                ModsError::Invalid(format!("{} vem de um endereço não permitido", f.path))
            })?
            .clone();
        let sha1 = f
            .hashes
            .get("sha1")
            .cloned()
            .ok_or_else(|| ModsError::Invalid(format!("{} sem hash", f.path)))?;
        planned.push((rel, url, sha1, f.file_size));
    }
    let profile = store
        .create(Profile {
            name: index.name.clone(),
            loader: if index.dependencies.contains_key("fabric-loader") {
                "legacy-fabric".into()
            } else {
                "vanilla".into()
            },
            loader_version: index.dependencies.get("fabric-loader").cloned(),
            ..template
        })
        .map_err(|e| ModsError::Invalid(e.to_string()))?;
    let game_dir = store.game_dir(&profile.id);
    let result = async {
        for prefix in ["overrides/", "client-overrides/"] {
            for i in 0..zip.len() {
                let mut entry = zip.by_index(i).map_err(|e| ModsError::Zip(e.to_string()))?;
                let Some(rel) = entry.name().strip_prefix(prefix).map(str::to_owned) else {
                    continue;
                };
                if rel.is_empty() || entry.is_dir() {
                    continue;
                }
                let dest = game_dir.join(safe_relative(&rel)?);
                if let Some(p) = dest.parent() {
                    std::fs::create_dir_all(p)?;
                }
                let mut out = std::fs::File::create(&dest)?;
                std::io::copy(&mut entry, &mut out)?;
            }
        }
        let tasks = planned
            .into_iter()
            .map(|(rel, url, sha1, size)| DownloadTask {
                url,
                dest: game_dir.join(rel),
                sha1: Some(sha1),
                size: Some(size),
            })
            .collect();
        download_all(http, tasks, options).await?;
        Ok::<(), ModsError>(())
    }
    .await;
    if let Err(e) = result {
        // Não deixa um perfil pela metade.
        let _ = store.delete(&profile.id);
        return Err(e);
    }
    Ok(profile)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    fn make_pack(path: &Path, index: &serde_json::Value, overrides: &[(&str, &[u8])]) {
        let mut z = zip::ZipWriter::new(std::fs::File::create(path).unwrap());
        z.start_file(
            "modrinth.index.json",
            zip::write::SimpleFileOptions::default(),
        )
        .unwrap();
        z.write_all(index.to_string().as_bytes()).unwrap();
        for (name, data) in overrides {
            z.start_file(*name, zip::write::SimpleFileOptions::default())
                .unwrap();
            z.write_all(data).unwrap();
        }
        z.finish().unwrap();
    }

    fn index(mc: &str, path: &str, url: &str) -> serde_json::Value {
        serde_json::json!({
            "formatVersion": 1, "game": "minecraft", "versionId": "1", "name": "PvP Leve",
            "files": [{ "path": path, "hashes": {"sha1": "x"}, "downloads": [url], "fileSize": 1 }],
            "dependencies": { "minecraft": mc, "fabric-loader": "0.20.1" }
        })
    }

    #[test]
    fn validates_paths_and_urls() {
        assert!(safe_relative("mods/a.jar").is_ok());
        assert!(safe_relative("../a.jar").is_err());
        assert!(safe_relative("/etc/passwd").is_err());
        assert!(safe_relative("mods\\..\\x").is_err());
        assert!(allowed_url("https://cdn.modrinth.com/data/x/a.jar"));
        assert!(!allowed_url("http://cdn.modrinth.com/a.jar"));
        assert!(!allowed_url("https://evil.example.com/a.jar"));
    }

    #[test]
    fn inspects_and_rejects_other_versions() {
        let dir = tempfile::tempdir().unwrap();
        let ok = dir.path().join("ok.mrpack");
        make_pack(
            &ok,
            &index("1.8.9", "mods/a.jar", "https://cdn.modrinth.com/a.jar"),
            &[],
        );
        let info = inspect(&ok).unwrap();
        assert_eq!(
            info,
            PackInfo {
                name: "PvP Leve".into(),
                loader_version: Some("0.20.1".into()),
                file_count: 1
            }
        );
        let new = dir.path().join("new.mrpack");
        make_pack(
            &new,
            &index("1.21.1", "mods/a.jar", "https://cdn.modrinth.com/a.jar"),
            &[],
        );
        assert!(inspect(&new).unwrap_err().to_string().contains("1.21.1"));
    }

    #[tokio::test]
    async fn refuses_dangerous_packs_without_creating_profile() {
        let dir = tempfile::tempdir().unwrap();
        let store = ProfileStore::new(dir.path().join("instances"));
        let bad = dir.path().join("bad.mrpack");
        make_pack(
            &bad,
            &index("1.8.9", "../../fora.jar", "https://cdn.modrinth.com/a.jar"),
            &[],
        );
        let err = import(
            &bad,
            &store,
            Profile::default(),
            &rixs_core::http::client(),
            &DownloadOptions::default(),
        )
        .await
        .unwrap_err();
        assert!(err.to_string().contains("perigoso"));
        assert!(store.list().unwrap().is_empty());
    }

    #[tokio::test]
    async fn imports_overrides_into_new_profile() {
        // Os downloads dos arquivos passam pelo motor de download (testado no rixs-core);
        // aqui o pack só tem overrides para não depender da internet.
        let dir = tempfile::tempdir().unwrap();
        let store = ProfileStore::new(dir.path().join("instances"));
        let mut idx = index("1.8.9", "mods/meu.jar", "https://cdn.modrinth.com/m.jar");
        idx["files"] = serde_json::json!([]);
        let pack = dir.path().join("p.mrpack");
        make_pack(
            &pack,
            &idx,
            &[
                ("overrides/config/x.json", b"{}"),
                ("client-overrides/options.txt", b"fov:0.5\n"),
            ],
        );
        let profile = import(
            &pack,
            &store,
            Profile::default(),
            &rixs_core::http::client(),
            &DownloadOptions::default(),
        )
        .await
        .unwrap();
        assert_eq!(profile.name, "PvP Leve");
        assert_eq!(profile.loader, "legacy-fabric");
        assert_eq!(profile.loader_version.as_deref(), Some("0.20.1"));
        let game = store.game_dir(&profile.id);
        assert_eq!(
            std::fs::read_to_string(game.join("options.txt")).unwrap(),
            "fov:0.5\n"
        );
        assert!(game.join("config/x.json").is_file());
    }
}
