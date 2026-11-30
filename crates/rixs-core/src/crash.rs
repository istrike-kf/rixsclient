//! Analisador de crash: lê o relatório e o fim do log do jogo e reconhece as causas mais comuns,
//! para o launcher explicar em português o que aconteceu e o que fazer.

use std::path::Path;

/// Causas conhecidas (cada uma tem título e conselho traduzidos na interface: `crash.<id>.*`).
const RULES: &[(&str, &[&str])] = &[
    (
        "memory",
        &["java.lang.OutOfMemoryError", "GC overhead limit exceeded"],
    ),
    (
        "ram-too-high",
        &[
            "Could not reserve enough space",
            "Invalid maximum heap size",
            "Error occurred during initialization of VM",
        ],
    ),
    (
        "video",
        &[
            "Pixel format not accelerated",
            "No OpenGL context found",
            "GL_ARB_vertex_buffer_object",
            "org.lwjgl.LWJGLException",
            "EXCEPTION_ACCESS_VIOLATION",
            "ig75icd64.dll",
            "atioglxx.dll",
            "nvoglv",
        ],
    ),
    (
        "java-new",
        &[
            "cannot be cast to class java.net.URLClassLoader",
            "jdk.internal.loader.ClassLoaders$AppClassLoader",
        ],
    ),
    ("java-old", &["UnsupportedClassVersionError"]),
    (
        "mixin",
        &[
            "Mixin apply failed",
            "MixinApplyError",
            "InvalidInjectionException",
            "MixinTransformerError",
        ],
    ),
    ("optifine", &["optifine.", "net.optifine"]),
    (
        "mod",
        &[
            "NoSuchMethodError",
            "NoClassDefFoundError",
            "ClassNotFoundException",
        ],
    ),
];

/// Procura a causa num texto (relatório + log). `None` se não reconhecer.
#[must_use]
pub fn diagnose(text: &str) -> Option<&'static str> {
    // "optifine" só conta junto de um erro de classe/método (o nome aparece em todo log).
    for (id, needles) in RULES {
        if *id == "optifine" {
            let class_error = [
                "NoSuchMethodError",
                "NoSuchFieldError",
                "NoClassDefFoundError",
            ]
            .iter()
            .any(|e| text.contains(e));
            if class_error && needles.iter().any(|n| text.contains(n)) {
                return Some(id);
            }
            continue;
        }
        if needles.iter().any(|n| text.contains(n)) {
            return Some(id);
        }
    }
    None
}

/// Lê o fim de um arquivo (até `max` bytes) como texto.
fn tail(path: &Path, max: u64) -> String {
    use std::io::{Read as _, Seek as _, SeekFrom};
    let Ok(mut f) = std::fs::File::open(path) else {
        return String::new();
    };
    let len = f.metadata().map(|m| m.len()).unwrap_or(0);
    if len > max {
        let _ = f.seek(SeekFrom::Start(len - max));
    }
    let mut buf = Vec::new();
    let _ = f.take(max).read_to_end(&mut buf);
    String::from_utf8_lossy(&buf).into_owned()
}

/// Analisa o relatório de crash (se houver) e o `logs/latest.log` da pasta do jogo.
#[must_use]
pub fn analyze(game_dir: &Path, crash_report: Option<&Path>) -> Option<&'static str> {
    let mut text = String::new();
    if let Some(report) = crash_report {
        text.push_str(&tail(report, 256 * 1024));
    }
    text.push_str(&tail(&game_dir.join("logs").join("latest.log"), 256 * 1024));
    diagnose(&text)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn recognizes_common_causes() {
        assert_eq!(
            diagnose("Exception in thread \"main\" java.lang.OutOfMemoryError: Java heap space"),
            Some("memory")
        );
        assert_eq!(
            diagnose("org.lwjgl.LWJGLException: Pixel format not accelerated"),
            Some("video")
        );
        assert_eq!(
            diagnose(
                "class jdk.internal.loader.ClassLoaders$AppClassLoader cannot be cast to class java.net.URLClassLoader"
            ),
            Some("java-new")
        );
        assert_eq!(
            diagnose("Mixin apply failed rixsclient.mixins.json:Foo -> bar"),
            Some("mixin")
        );
        assert_eq!(
            diagnose("java.lang.NoSuchMethodError: net.optifine.Config.foo()"),
            Some("optifine")
        );
        assert_eq!(
            diagnose("[Client thread/INFO]: OptiFine carregado, tudo certo"),
            None
        );
        assert_eq!(diagnose("tudo normal"), None);
    }

    #[test]
    fn reads_latest_log() {
        let dir = tempfile::tempdir().unwrap();
        std::fs::create_dir_all(dir.path().join("logs")).unwrap();
        std::fs::write(
            dir.path().join("logs/latest.log"),
            "linha\njava.lang.OutOfMemoryError: Java heap space\n",
        )
        .unwrap();
        assert_eq!(analyze(dir.path(), None), Some("memory"));
    }
}
