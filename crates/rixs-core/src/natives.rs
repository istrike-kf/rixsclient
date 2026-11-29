//! Extrai as bibliotecas nativas (`.dll`, `.so`, `.dylib`) para a pasta de natives da execução.

use crate::library::ResolvedLibrary;
use std::io;
use std::path::Path;

const NATIVE_EXTENSIONS: [&str; 4] = [".dll", ".so", ".dylib", ".jnilib"];

/// Extrai os natives de todas as bibliotecas marcadas com `extract`.
///
/// Os arquivos nativos vão para a raiz da pasta (é onde o LWJGL procura);
/// nas bibliotecas antigas, o resto do conteúdo mantém a estrutura de pastas.
///
/// # Errors
/// Erro ao ler um jar ou gravar um arquivo.
pub fn extract_natives(
    libraries: &[ResolvedLibrary],
    libraries_dir: &Path,
    natives_dir: &Path,
) -> io::Result<usize> {
    std::fs::create_dir_all(natives_dir)?;
    let mut count = 0;
    for lib in libraries {
        let Some(exclude) = &lib.extract else {
            continue;
        };
        let jar = libraries_dir.join(&lib.path);
        let file = std::fs::File::open(&jar)?;
        let mut archive = zip::ZipArchive::new(file).map_err(io::Error::other)?;
        for i in 0..archive.len() {
            let mut entry = archive.by_index(i).map_err(io::Error::other)?;
            if entry.is_dir() {
                continue;
            }
            let Some(name) = entry.enclosed_name() else {
                continue;
            };
            let name_str = name.to_string_lossy().replace('\\', "/");
            if exclude
                .iter()
                .any(|prefix| name_str.starts_with(prefix.as_str()))
            {
                continue;
            }
            let is_native = NATIVE_EXTENSIONS.iter().any(|ext| name_str.ends_with(ext));
            let dest = if is_native {
                natives_dir.join(name.file_name().unwrap_or_default())
            } else if !lib.classpath {
                natives_dir.join(&name)
            } else {
                continue;
            };
            if let Some(parent) = dest.parent() {
                std::fs::create_dir_all(parent)?;
            }
            let mut out = std::fs::File::create(&dest)?;
            io::copy(&mut entry, &mut out)?;
            count += 1;
        }
    }
    Ok(count)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    fn make_jar(path: &Path, files: &[(&str, &[u8])]) {
        std::fs::create_dir_all(path.parent().unwrap()).unwrap();
        let mut zip = zip::ZipWriter::new(std::fs::File::create(path).unwrap());
        for (name, data) in files {
            zip.start_file(*name, zip::write::SimpleFileOptions::default())
                .unwrap();
            zip.write_all(data).unwrap();
        }
        zip.finish().unwrap();
    }

    #[test]
    fn extracts_legacy_and_modern_natives() {
        let dir = tempfile::tempdir().unwrap();
        let libs = dir.path().join("libraries");
        make_jar(
            &libs.join("old.jar"),
            &[("liblwjgl64.so", b"so"), ("META-INF/MANIFEST.MF", b"m")],
        );
        make_jar(
            &libs.join("new.jar"),
            &[
                ("linux/x64/org/lwjgl/liblwjgl.so", b"so3"),
                ("META-INF/x", b"m"),
                ("org/lwjgl/A.class", b"c"),
            ],
        );
        let resolved = vec![
            ResolvedLibrary {
                name: "old".into(),
                path: "old.jar".into(),
                url: String::new(),
                sha1: None,
                size: None,
                classpath: false,
                extract: Some(vec!["META-INF/".into()]),
            },
            ResolvedLibrary {
                name: "new".into(),
                path: "new.jar".into(),
                url: String::new(),
                sha1: None,
                size: None,
                classpath: true,
                extract: Some(vec!["META-INF/".into()]),
            },
            ResolvedLibrary {
                name: "plain".into(),
                path: "plain.jar".into(),
                url: String::new(),
                sha1: None,
                size: None,
                classpath: true,
                extract: None,
            },
        ];
        let natives = dir.path().join("natives/run");
        let n = extract_natives(&resolved, &libs, &natives).unwrap();
        assert_eq!(n, 2);
        assert_eq!(std::fs::read(natives.join("liblwjgl64.so")).unwrap(), b"so");
        assert_eq!(std::fs::read(natives.join("liblwjgl.so")).unwrap(), b"so3");
        assert!(!natives.join("META-INF").exists());
        assert!(!natives.join("org").exists());
    }
}
