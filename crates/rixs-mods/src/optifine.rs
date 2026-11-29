//! OptiFine para a 1.8.9, pelo fluxo guiado: a licença do OptiFine **não permite redistribuir**,
//! então o launcher abre o site oficial, o usuário baixa, e o launcher acha o arquivo na pasta
//! Downloads e instala. O OptiFine não funciona junto com o Legacy Fabric na 1.8.9: ele vira um
//! perfil próprio (vanilla + OptiFine, via LaunchWrapper).

use crate::ModsError;
use rixs_core::fsutil::write_atomic;
use rixs_core::paths::DataDirs;
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};

/// Página oficial de downloads.
pub const DOWNLOAD_PAGE: &str = "https://optifine.net/downloads";
const MC: &str = "1.8.9";

/// Um OptiFine encontrado no computador.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OptiFineJar {
    pub path: PathBuf,
    /// Ex.: `HD_U_M5`.
    pub version: String,
}

/// Lê a versão do nome do arquivo (`OptiFine_1.8.9_HD_U_M5.jar` → `HD_U_M5`).
#[must_use]
pub fn parse_file_name(name: &str) -> Option<String> {
    let rest = name.strip_prefix("preview_").unwrap_or(name);
    let version = rest.strip_prefix("OptiFine_1.8.9_")?.strip_suffix(".jar")?;
    let ok = !version.is_empty()
        && version
            .chars()
            .all(|c| c.is_ascii_alphanumeric() || c == '_');
    ok.then(|| version.to_owned())
}

/// Procura arquivos do OptiFine 1.8.9 nas pastas informadas (normalmente, Downloads).
#[must_use]
pub fn find_in(dirs: &[PathBuf]) -> Vec<OptiFineJar> {
    let mut out = Vec::new();
    for dir in dirs {
        let Ok(entries) = std::fs::read_dir(dir) else {
            continue;
        };
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            if let Some(version) = parse_file_name(&name) {
                out.push(OptiFineJar {
                    path: entry.path(),
                    version,
                });
            }
        }
    }
    out.sort_by(|a, b| b.version.cmp(&a.version));
    out
}

/// Pasta Downloads do usuário.
#[must_use]
pub fn download_dirs() -> Vec<PathBuf> {
    let mut v: Vec<PathBuf> = dirs::download_dir().into_iter().collect();
    if let Some(home) = dirs::home_dir() {
        let fallback = home.join("Downloads");
        if !v.contains(&fallback) {
            v.push(fallback);
        }
    }
    v
}

/// Id da versão do perfil com OptiFine.
#[must_use]
pub fn version_id(version: &str) -> String {
    format!("{MC}-OptiFine_{version}")
}

/// Coordenada Maven do jar do OptiFine já preparado.
#[must_use]
pub fn library_name(version: &str) -> String {
    format!("optifine:OptiFine:{MC}_{version}")
}

/// JSON de versão: herda da 1.8.9, troca a classe principal pelo LaunchWrapper e adiciona o
/// tweaker do OptiFine aos argumentos da 1.8.9.
#[must_use]
pub fn version_json(version: &str, parent_minecraft_arguments: &str) -> serde_json::Value {
    serde_json::json!({
        "id": version_id(version),
        "inheritsFrom": MC,
        "type": "release",
        "mainClass": "net.minecraft.launchwrapper.Launch",
        "minecraftArguments": format!("{parent_minecraft_arguments} --tweakClass optifine.OptiFineTweaker"),
        "libraries": [
            { "name": library_name(version) },
            { "name": "net.minecraft:launchwrapper:1.12" }
        ]
    })
}

/// Instala o OptiFine a partir do arquivo baixado pelo usuário: gera o jar do OptiFine com o
/// `optifine.Patcher` (que vem dentro do próprio arquivo) e grava o JSON da versão.
/// Precisa da 1.8.9 já instalada (jar e JSON) e de um Java.
///
/// # Errors
/// Arquivo inválido, Patcher falhou ou erro de disco.
pub async fn install(jar: &OptiFineJar, dirs: &DataDirs, java: &Path) -> Result<String, ModsError> {
    let mc_jar = dirs.version_jar(MC);
    let mc_json = std::fs::read_to_string(dirs.version_json(MC))
        .map_err(|_| ModsError::Invalid("instale a 1.8.9 antes do OptiFine".into()))?;
    let parent: rixs_core::version::VersionJson =
        serde_json::from_str(&mc_json).map_err(|_| ModsError::Json("1.8.9"))?;
    let coord = rixs_core::maven::MavenCoord::parse(&library_name(&jar.version))
        .ok_or_else(|| ModsError::Invalid("versão do OptiFine inválida".into()))?;
    let out = dirs.libraries().join(coord.path());
    if let Some(p) = out.parent() {
        std::fs::create_dir_all(p)?;
    }
    let status = tokio::process::Command::new(java)
        .arg("-cp")
        .arg(&jar.path)
        .arg("optifine.Patcher")
        .arg(&mc_jar)
        .arg(&jar.path)
        .arg(&out)
        .status()
        .await?;
    if !status.success() || !out.is_file() {
        return Err(ModsError::Invalid(
            "o OptiFine não conseguiu se preparar. Baixe de novo em optifine.net e tente outra vez"
                .into(),
        ));
    }
    let id = version_id(&jar.version);
    let json = version_json(
        &jar.version,
        parent.minecraft_arguments.as_deref().unwrap_or_default(),
    );
    write_atomic(
        &dirs.version_json(&id),
        serde_json::to_string_pretty(&json)
            .map_err(|_| ModsError::Json("OptiFine"))?
            .as_bytes(),
    )?;
    Ok(id)
}

#[cfg(test)]
mod tests {
    use super::*;
    use rixs_core::version::VersionJson;

    #[test]
    fn parses_file_names() {
        assert_eq!(
            parse_file_name("OptiFine_1.8.9_HD_U_M5.jar").as_deref(),
            Some("HD_U_M5")
        );
        assert_eq!(
            parse_file_name("preview_OptiFine_1.8.9_HD_U_M6_pre1.jar").as_deref(),
            Some("HD_U_M6_pre1")
        );
        assert_eq!(parse_file_name("OptiFine_1.12.2_HD_U_G5.jar"), None);
        assert_eq!(parse_file_name("OptiFine_1.8.9_../x.jar"), None);
    }

    #[test]
    fn finds_jars_in_downloads() {
        let dir = tempfile::tempdir().unwrap();
        for n in [
            "OptiFine_1.8.9_HD_U_M5.jar",
            "OptiFine_1.8.9_HD_U_L5.jar",
            "outro.jar",
        ] {
            std::fs::write(dir.path().join(n), b"").unwrap();
        }
        let found = find_in(&[dir.path().to_path_buf(), dir.path().join("nao-existe")]);
        assert_eq!(
            found.iter().map(|j| j.version.as_str()).collect::<Vec<_>>(),
            ["HD_U_M5", "HD_U_L5"]
        );
    }

    #[test]
    fn version_json_inherits_and_uses_launchwrapper() {
        let parent = VersionJson::from_json(
            &std::fs::read_to_string(format!(
                "{}/../rixs-core/tests/fixtures/versions/1.8.9.json",
                env!("CARGO_MANIFEST_DIR")
            ))
            .unwrap(),
        )
        .unwrap();
        let json = version_json("HD_U_M5", parent.minecraft_arguments.as_deref().unwrap());
        let v = VersionJson::from_json(&json.to_string())
            .unwrap()
            .merge_onto(parent);
        assert_eq!(v.id, "1.8.9-OptiFine_HD_U_M5");
        assert_eq!(
            v.main_class.as_deref(),
            Some("net.minecraft.launchwrapper.Launch")
        );
        let args = v.minecraft_arguments.clone().unwrap();
        assert!(args.starts_with("--username ${auth_player_name}"));
        assert!(args.ends_with("--tweakClass optifine.OptiFineTweaker"));
        assert!(
            v.libraries
                .iter()
                .any(|l| l.name == "optifine:OptiFine:1.8.9_HD_U_M5")
        );
        assert_eq!(v.jar_id(), "1.8.9");
        let libs =
            rixs_core::library::resolve_libraries(&v, &rixs_core::platform::Platform::current());
        let of = libs
            .iter()
            .find(|l| l.name.starts_with("optifine:"))
            .unwrap();
        assert_eq!(
            of.path,
            "optifine/OptiFine/1.8.9_HD_U_M5/OptiFine-1.8.9_HD_U_M5.jar"
        );
    }
}
