//! Biblioteca local de skins (`skins/`), usada como skin local nas contas offline.

use crate::fsutil::write_atomic;
use std::path::{Path, PathBuf};

/// Lê largura e altura do cabeçalho PNG.
#[must_use]
pub fn png_size(bytes: &[u8]) -> Option<(u32, u32)> {
    const SIG: [u8; 8] = [0x89, b'P', b'N', b'G', 0x0D, 0x0A, 0x1A, 0x0A];
    if bytes.len() < 24 || bytes[..8] != SIG || &bytes[12..16] != b"IHDR" {
        return None;
    }
    let w = u32::from_be_bytes(bytes[16..20].try_into().ok()?);
    let h = u32::from_be_bytes(bytes[20..24].try_into().ok()?);
    Some((w, h))
}

/// Nome de arquivo seguro para a skin.
#[must_use]
pub fn safe_name(name: &str) -> String {
    let base: String = name
        .trim_end_matches(".png")
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || matches!(c, '-' | '_' | ' '))
        .take(32)
        .collect();
    let base = base.trim();
    if base.is_empty() {
        "skin".into()
    } else {
        base.to_owned()
    }
}

#[derive(Debug, thiserror::Error)]
pub enum SkinError {
    #[error("a skin precisa ser um PNG de 64×64 ou 64×32")]
    Invalid,
    #[error("erro de disco: {0}")]
    Io(#[from] std::io::Error),
}

/// Guarda uma skin. Devolve o nome do arquivo.
///
/// # Errors
/// PNG inválido ou erro de disco.
pub fn import(dir: &Path, name: &str, bytes: &[u8]) -> Result<String, SkinError> {
    if bytes.len() > 64 * 1024 || !matches!(png_size(bytes), Some((64, 64 | 32))) {
        return Err(SkinError::Invalid);
    }
    let file = format!("{}.png", safe_name(name));
    write_atomic(&dir.join(&file), bytes)?;
    Ok(file)
}

/// Skins guardadas (nomes de arquivo).
#[must_use]
pub fn list(dir: &Path) -> Vec<String> {
    let mut out: Vec<String> = std::fs::read_dir(dir)
        .into_iter()
        .flatten()
        .flatten()
        .map(|e| e.file_name().to_string_lossy().into_owned())
        .filter(|n| n.ends_with(".png"))
        .collect();
    out.sort();
    out
}

/// Caminho de uma skin guardada, se existir (nunca sai da pasta).
#[must_use]
pub fn path(dir: &Path, file: &str) -> Option<PathBuf> {
    let safe = format!("{}.png", safe_name(file));
    let p = dir.join(safe);
    p.is_file().then_some(p)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn png(w: u32, h: u32) -> Vec<u8> {
        let mut v = vec![0x89, b'P', b'N', b'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13];
        v.extend_from_slice(b"IHDR");
        v.extend_from_slice(&w.to_be_bytes());
        v.extend_from_slice(&h.to_be_bytes());
        v.extend_from_slice(&[8, 6, 0, 0, 0]);
        v
    }

    #[test]
    fn validates_and_stores() {
        let dir = tempfile::tempdir().unwrap();
        assert_eq!(png_size(&png(64, 32)), Some((64, 32)));
        assert_eq!(
            import(dir.path(), "Minha Skin!.png", &png(64, 64)).unwrap(),
            "Minha Skin.png"
        );
        assert!(matches!(
            import(dir.path(), "x", &png(128, 128)),
            Err(SkinError::Invalid)
        ));
        assert!(matches!(
            import(dir.path(), "x", b"nao e png"),
            Err(SkinError::Invalid)
        ));
        assert_eq!(list(dir.path()), ["Minha Skin.png"]);
        assert!(path(dir.path(), "Minha Skin.png").is_some());
        assert!(path(dir.path(), "../../etc/passwd").is_none());
    }
}
