//! `options.txt` do Minecraft: Modo Batata (seção 2.9 do prompt).

use crate::fsutil::write_atomic;
use std::path::Path;

/// Opções leves para PC fraco (formato da 1.8.9).
pub const POTATO: &[(&str, &str)] = &[
    ("renderDistance", "6"),
    ("particles", "2"),
    ("renderClouds", "false"),
    ("fancyGraphics", "false"),
    ("enableVsync", "false"),
    ("ao", "0"),
    ("mipmapLevels", "0"),
    ("entityShadows", "false"),
    ("useVbo", "true"),
    ("maxFps", "120"),
];

/// Junta as opções ao `options.txt` existente, mantendo todo o resto (teclas, idioma...).
///
/// # Errors
/// Erro de disco.
pub fn apply(game_dir: &Path, values: &[(&str, &str)]) -> std::io::Result<()> {
    let path = game_dir.join("options.txt");
    let current = std::fs::read_to_string(&path).unwrap_or_default();
    let mut lines: Vec<String> = current.lines().map(str::to_owned).collect();
    for (key, value) in values {
        let prefix = format!("{key}:");
        match lines.iter_mut().find(|l| l.starts_with(&prefix)) {
            Some(line) => *line = format!("{key}:{value}"),
            None => lines.push(format!("{key}:{value}")),
        }
    }
    let mut out = lines.join("\n");
    out.push('\n');
    write_atomic(&path, out.as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn merges_without_losing_other_options() {
        let dir = tempfile::tempdir().unwrap();
        std::fs::write(
            dir.path().join("options.txt"),
            "lang:pt_BR\nrenderDistance:16\nkey_key.forward:17\n",
        )
        .unwrap();
        apply(dir.path(), POTATO).unwrap();
        let text = std::fs::read_to_string(dir.path().join("options.txt")).unwrap();
        assert!(text.contains("lang:pt_BR"));
        assert!(text.contains("key_key.forward:17"));
        assert!(text.contains("renderDistance:6"));
        assert!(!text.contains("renderDistance:16"));
        assert!(text.contains("renderClouds:false"));
        // Sem options.txt: cria só com as opções leves.
        let empty = tempfile::tempdir().unwrap();
        apply(empty.path(), POTATO).unwrap();
        assert!(
            std::fs::read_to_string(empty.path().join("options.txt"))
                .unwrap()
                .contains("particles:2")
        );
    }
}
