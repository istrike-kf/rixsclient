//! Utilidades de arquivo: gravação atômica e hashes.

use sha1::{Digest, Sha1};
use std::io::{self, Read, Write};
use std::path::Path;

/// Grava um arquivo de forma atômica: escreve em `<nome>.tmp` e renomeia.
///
/// # Errors
/// Erros de E/S ao criar a pasta, escrever ou renomear.
pub fn write_atomic(path: &Path, contents: &[u8]) -> io::Result<()> {
    if let Some(parent) = path.parent() {
        std::fs::create_dir_all(parent)?;
    }
    let mut tmp_name = path.file_name().unwrap_or_default().to_os_string();
    tmp_name.push(".tmp");
    let tmp = path.with_file_name(tmp_name);
    {
        let mut file = std::fs::File::create(&tmp)?;
        file.write_all(contents)?;
        file.sync_all()?;
    }
    std::fs::rename(&tmp, path)
}

/// SHA-1 de um arquivo, em hexadecimal minúsculo.
///
/// # Errors
/// Se o arquivo não puder ser lido.
pub fn sha1_file(path: &Path) -> io::Result<String> {
    let mut file = std::fs::File::open(path)?;
    let mut hasher = Sha1::new();
    let mut buf = vec![0u8; 64 * 1024];
    loop {
        let n = file.read(&mut buf)?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Ok(hex::encode(hasher.finalize()))
}

/// SHA-1 de bytes em memória.
#[must_use]
pub fn sha1_bytes(bytes: &[u8]) -> String {
    hex::encode(Sha1::digest(bytes))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn atomic_write_and_hash() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("a/b/file.json");
        write_atomic(&path, b"abc").unwrap();
        assert_eq!(std::fs::read(&path).unwrap(), b"abc");
        assert!(!path.with_file_name("file.json.tmp").exists());
        let expected = "a9993e364706816aba3e25717850c26c9cd0d89d";
        assert_eq!(sha1_file(&path).unwrap(), expected);
        assert_eq!(sha1_bytes(b"abc"), expected);
    }
}
