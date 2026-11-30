//! Importar de outros launchers (Launcher oficial, TLauncher e outros que usam a pasta
//! `.minecraft`): lista de servidores, resource packs e opções (teclas, sensibilidade, som...).

use std::path::{Path, PathBuf};

/// O que foi trazido.
#[derive(Debug, Default, Clone, PartialEq, Eq, serde::Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ImportSummary {
    pub servers: bool,
    pub options: bool,
    pub resource_packs: usize,
}

/// Pasta `.minecraft` padrão do sistema.
#[must_use]
pub fn default_minecraft_dir() -> Option<PathBuf> {
    if cfg!(target_os = "windows") {
        dirs::data_dir().map(|d| d.join(".minecraft"))
    } else if cfg!(target_os = "macos") {
        dirs::data_dir().map(|d| d.join("minecraft"))
    } else {
        dirs::home_dir().map(|d| d.join(".minecraft"))
    }
}

/// Opções que não trazemos (dependem do PC ou da versão; o launcher cuida delas).
const SKIP_OPTIONS: &[&str] = &[
    "version",
    "lastServer",
    "resourcePacks",
    "incompatibleResourcePacks",
];

fn merge_options(from: &Path, to: &Path) -> std::io::Result<bool> {
    let Ok(src) = std::fs::read_to_string(from) else {
        return Ok(false);
    };
    let mut lines: Vec<String> = std::fs::read_to_string(to)
        .unwrap_or_default()
        .lines()
        .map(str::to_owned)
        .collect();
    let mut changed = false;
    for line in src.lines() {
        let Some((key, _)) = line.split_once(':') else {
            continue;
        };
        if SKIP_OPTIONS.contains(&key) {
            continue;
        }
        let prefix = format!("{key}:");
        if let Some(existing) = lines.iter_mut().find(|l| l.starts_with(&prefix)) {
            if existing != line {
                *existing = line.to_owned();
                changed = true;
            }
        } else {
            lines.push(line.to_owned());
            changed = true;
        }
    }
    if changed {
        crate::fsutil::write_atomic(to, (lines.join("\n") + "\n").as_bytes())?;
    }
    Ok(changed)
}

/// Traz servidores, opções e resource packs de `source` (uma pasta `.minecraft`) para `game_dir`.
/// Não apaga nada: servidores só são copiados se o perfil ainda não tiver lista; packs que já
/// existem são mantidos.
///
/// # Errors
/// Erro de disco.
pub fn import(source: &Path, game_dir: &Path) -> std::io::Result<ImportSummary> {
    std::fs::create_dir_all(game_dir)?;
    let mut summary = ImportSummary::default();
    let servers = source.join("servers.dat");
    let dest_servers = game_dir.join("servers.dat");
    if servers.is_file() && !dest_servers.is_file() {
        std::fs::copy(&servers, &dest_servers)?;
        summary.servers = true;
    }
    summary.options = merge_options(&source.join("options.txt"), &game_dir.join("options.txt"))?;
    let packs = source.join("resourcepacks");
    if let Ok(entries) = std::fs::read_dir(&packs) {
        let dest = game_dir.join("resourcepacks");
        std::fs::create_dir_all(&dest)?;
        for e in entries.flatten() {
            let path = e.path();
            let is_zip = path
                .extension()
                .is_some_and(|x| x.eq_ignore_ascii_case("zip"));
            if !is_zip {
                continue;
            }
            let target = dest.join(e.file_name());
            if !target.exists() {
                std::fs::copy(&path, &target)?;
                summary.resource_packs += 1;
            }
        }
    }
    Ok(summary)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn imports_without_overwriting() {
        let src = tempfile::tempdir().unwrap();
        let dst = tempfile::tempdir().unwrap();
        std::fs::write(src.path().join("servers.dat"), b"nbt").unwrap();
        std::fs::write(
            src.path().join("options.txt"),
            "key_key.sprint:29\nmouseSensitivity:0.7\nversion:1343\n",
        )
        .unwrap();
        std::fs::create_dir_all(src.path().join("resourcepacks")).unwrap();
        std::fs::write(src.path().join("resourcepacks/Pack16x.zip"), b"zip").unwrap();
        std::fs::write(src.path().join("resourcepacks/leia.txt"), b"x").unwrap();
        std::fs::write(
            dst.path().join("options.txt"),
            "lang:pt_BR\nmouseSensitivity:0.5\n",
        )
        .unwrap();

        let s = import(src.path(), dst.path()).unwrap();
        assert!(s.servers && s.options);
        assert_eq!(s.resource_packs, 1);
        let opts = std::fs::read_to_string(dst.path().join("options.txt")).unwrap();
        assert!(opts.contains("lang:pt_BR"));
        assert!(opts.contains("mouseSensitivity:0.7"));
        assert!(opts.contains("key_key.sprint:29"));
        assert!(!opts.contains("version:"));
        // De novo: nada muda.
        let again = import(src.path(), dst.path()).unwrap();
        assert_eq!(again, ImportSummary::default());
    }
}
