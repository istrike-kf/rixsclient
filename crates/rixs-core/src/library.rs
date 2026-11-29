//! Transforma a lista `libraries` de uma versão na lista final de arquivos para baixar,
//! colocar no classpath e extrair (natives), para a plataforma atual.

use crate::maven::MavenCoord;
use crate::platform::{Arch, OsName, Platform};
use crate::rules;
use crate::version::{Artifact, Library, VersionJson};
use std::collections::HashSet;

/// Repositório padrão das bibliotecas da Mojang.
pub const MOJANG_LIBRARIES: &str = "https://libraries.minecraft.net/";
/// Maven Central, usado para trocar natives do LWJGL em Linux ARM64.
pub const MAVEN_CENTRAL: &str = "https://repo1.maven.org/maven2/";

/// Uma biblioteca pronta para baixar.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ResolvedLibrary {
    /// Coordenada Maven original.
    pub name: String,
    /// Caminho relativo dentro da pasta `libraries/` (sempre com `/`).
    pub path: String,
    pub url: String,
    pub sha1: Option<String>,
    pub size: Option<u64>,
    /// Vai no classpath do jogo.
    pub classpath: bool,
    /// Natives: extrair para a pasta de natives, ignorando estes prefixos.
    pub extract: Option<Vec<String>>,
}

fn join_url(base: &str, path: &str) -> String {
    if base.ends_with('/') {
        format!("{base}{path}")
    } else {
        format!("{base}/{path}")
    }
}

fn from_artifact(
    lib: &Library,
    artifact: &Artifact,
    coord: Option<&MavenCoord>,
) -> Option<(String, String)> {
    let path = artifact
        .path
        .clone()
        .or_else(|| coord.map(MavenCoord::path))?;
    let url = if artifact.url.is_empty() {
        join_url(lib.url.as_deref().unwrap_or(MOJANG_LIBRARIES), &path)
    } else {
        artifact.url.clone()
    };
    Some((path, url))
}

/// Natives modernos (`org.lwjgl:lwjgl:3.3.3:natives-macos-arm64`): o classificador diz a arquitetura.
fn modern_native_matches(classifier: &str, platform: &Platform) -> bool {
    let arch_suffix = ["-arm64", "-aarch64", "-x86"]
        .into_iter()
        .find(|s| classifier.ends_with(s));
    match arch_suffix {
        Some("-arm64" | "-aarch64") => platform.arch == Arch::Aarch64,
        Some(_) => platform.arch == Arch::X86,
        None => match platform.os {
            // Linux não tem natives x86 separados; no ARM64 trocamos pelo build ARM (abaixo).
            OsName::Linux => true,
            _ => platform.arch == Arch::X86_64,
        },
    }
}

/// Resolve as bibliotecas de uma versão (já com a herança resolvida).
#[must_use]
pub fn resolve_libraries(version: &VersionJson, platform: &Platform) -> Vec<ResolvedLibrary> {
    let mut out: Vec<ResolvedLibrary> = Vec::new();
    let mut seen = HashSet::new();
    let mut push = |lib: ResolvedLibrary| {
        if seen.insert(lib.path.clone()) {
            out.push(lib);
        }
    };

    for lib in &version.libraries {
        if !rules::allowed(&lib.rules, platform) {
            continue;
        }
        let coord = MavenCoord::parse(&lib.name);

        // Formato antigo: `natives` mapeia o sistema para um classificador.
        if let Some(natives) = &lib.natives {
            if let Some(classifier) = natives.get(platform.os.rule_name()) {
                let classifier = classifier.replace("${arch}", platform.arch.bits());
                let artifact = lib
                    .downloads
                    .as_ref()
                    .and_then(|d| d.classifiers.as_ref())
                    .and_then(|c| c.get(&classifier))
                    .cloned()
                    .unwrap_or_default();
                let native_coord = coord.as_ref().map(|c| c.with_classifier(&classifier));
                if let Some((path, url)) = from_artifact(lib, &artifact, native_coord.as_ref()) {
                    push(ResolvedLibrary {
                        name: lib.name.clone(),
                        path,
                        url,
                        sha1: artifact.sha1.clone(),
                        size: artifact.size,
                        classpath: false,
                        extract: Some(
                            lib.extract
                                .as_ref()
                                .map(|e| e.exclude.clone())
                                .unwrap_or_default(),
                        ),
                    });
                }
            }
            // Algumas bibliotecas antigas têm natives e também um jar normal.
            if let Some(artifact) = lib.downloads.as_ref().and_then(|d| d.artifact.as_ref())
                && let Some((path, url)) = from_artifact(lib, artifact, coord.as_ref())
            {
                push(ResolvedLibrary {
                    name: lib.name.clone(),
                    path,
                    url,
                    sha1: artifact.sha1.clone(),
                    size: artifact.size,
                    classpath: true,
                    extract: None,
                });
            }
            continue;
        }

        // Formato novo: natives são bibliotecas normais com classificador `natives-*`.
        let native_classifier = coord
            .as_ref()
            .and_then(|c| c.classifier.as_deref())
            .filter(|c| c.starts_with("natives-"));
        if let Some(classifier) = native_classifier
            && !modern_native_matches(classifier, platform)
        {
            continue;
        }

        // Linux ARM64: a Mojang não publica natives do LWJGL para ele; usa os oficiais do LWJGL.
        if platform.os == OsName::Linux
            && platform.arch == Arch::Aarch64
            && native_classifier == Some("natives-linux")
            && let Some(c) = coord.as_ref().filter(|c| c.group == "org.lwjgl")
        {
            let arm = c.with_classifier("natives-linux-arm64");
            let path = arm.path();
            push(ResolvedLibrary {
                name: arm.to_string(),
                url: join_url(MAVEN_CENTRAL, &path),
                path,
                sha1: None,
                size: None,
                classpath: true,
                extract: Some(vec!["META-INF/".into()]),
            });
            continue;
        }

        let artifact = lib
            .downloads
            .as_ref()
            .and_then(|d| d.artifact.clone())
            .unwrap_or_else(|| Artifact {
                sha1: lib.sha1.clone(),
                size: lib.size,
                ..Artifact::default()
            });
        if let Some((path, url)) = from_artifact(lib, &artifact, coord.as_ref()) {
            push(ResolvedLibrary {
                name: lib.name.clone(),
                path,
                url,
                sha1: artifact.sha1.clone(),
                size: artifact.size,
                classpath: true,
                extract: native_classifier.map(|_| vec!["META-INF/".into()]),
            });
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::version::tests::fixture;

    fn names(libs: &[ResolvedLibrary]) -> Vec<&str> {
        libs.iter().map(|l| l.path.as_str()).collect()
    }

    #[test]
    fn legacy_natives_on_windows_x64() {
        let libs = resolve_libraries(
            &fixture("1.8.9"),
            &Platform::new(OsName::Windows, Arch::X86_64),
        );
        let natives: Vec<_> = libs.iter().filter(|l| l.extract.is_some()).collect();
        assert!(natives.iter().any(|l| {
            l.path
                .ends_with("lwjgl-platform-2.9.4-nightly-20150209-natives-windows.jar")
        }));
        assert!(natives.iter().any(|l| {
            l.path
                .ends_with("twitch-platform-6.5-natives-windows-64.jar")
        }));
        assert!(natives.iter().all(|l| !l.classpath));
        assert!(natives.iter().all(|l| l.sha1.is_some()));
        assert_eq!(
            natives[0].extract.as_deref(),
            Some(&["META-INF/".to_owned()][..])
        );
        // lwjgl 2.9.2 é só para macOS.
        assert!(!names(&libs).iter().any(|p| p.contains("2.9.2-nightly")));
    }

    #[test]
    fn legacy_natives_on_macos() {
        let libs = resolve_libraries(&fixture("1.8.9"), &Platform::new(OsName::Osx, Arch::X86_64));
        assert!(
            names(&libs)
                .iter()
                .any(|p| p.ends_with("lwjgl-platform-2.9.2-nightly-20140822-natives-osx.jar"))
        );
        assert!(!names(&libs).iter().any(|p| p.contains("2.9.4-nightly")));
    }

    #[test]
    fn modern_natives_pick_the_right_arch() {
        let v = fixture("1.21.11");
        let win = resolve_libraries(&v, &Platform::new(OsName::Windows, Arch::X86_64));
        let lwjgl_natives: Vec<_> = names(&win)
            .into_iter()
            .filter(|p| p.contains("/lwjgl/3.3.3/lwjgl-3.3.3-natives"))
            .collect();
        assert_eq!(
            lwjgl_natives,
            vec!["org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-windows.jar"]
        );

        let mac_arm = resolve_libraries(&v, &Platform::new(OsName::Osx, Arch::Aarch64));
        assert!(
            names(&mac_arm).contains(&"org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-macos-arm64.jar")
        );
        assert!(!names(&mac_arm).contains(&"org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-macos.jar"));

        let linux = resolve_libraries(&v, &Platform::new(OsName::Linux, Arch::X86_64));
        assert!(names(&linux).contains(&"org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-linux.jar"));
        assert!(!names(&linux).iter().any(|p| p.contains("natives-windows")));
    }

    #[test]
    fn linux_arm64_uses_lwjgl_builds() {
        let libs = resolve_libraries(
            &fixture("1.21.11"),
            &Platform::new(OsName::Linux, Arch::Aarch64),
        );
        let arm = libs
            .iter()
            .find(|l| l.path == "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-linux-arm64.jar")
            .expect("natives ARM do LWJGL");
        assert!(arm.url.starts_with(MAVEN_CENTRAL));
        assert!(!names(&libs).contains(&"org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3-natives-linux.jar"));
    }

    #[test]
    fn modern_natives_are_on_classpath_and_extracted() {
        let libs = resolve_libraries(
            &fixture("26.3"),
            &Platform::new(OsName::Linux, Arch::X86_64),
        );
        let n = libs
            .iter()
            .find(|l| l.path.ends_with("natives-linux.jar"))
            .unwrap();
        assert!(n.classpath);
        assert!(n.extract.is_some());
    }

    #[test]
    fn fabric_libraries_use_their_maven() {
        let fabric = fixture("fabric-loader-1.21.11").merge_onto(fixture("1.21.11"));
        let libs = resolve_libraries(&fabric, &Platform::new(OsName::Linux, Arch::X86_64));
        let asm = libs
            .iter()
            .find(|l| l.name.starts_with("org.ow2.asm:asm:"))
            .unwrap();
        assert!(
            asm.url
                .starts_with("https://maven.fabricmc.net/org/ow2/asm/asm/")
        );
        assert!(asm.sha1.is_some());
        assert!(asm.size.is_some());
    }

    #[test]
    fn legacy_fabric_natives_come_from_its_maven() {
        let v = fixture("legacy-fabric-loader-1.8.9").merge_onto(fixture("1.8.9"));
        for os in [OsName::Windows, OsName::Osx, OsName::Linux] {
            let libs = resolve_libraries(&v, &Platform::new(os, Arch::X86_64));
            let natives: Vec<_> = libs
                .iter()
                .filter(|l| l.extract.is_some() && l.name.contains("lwjgl"))
                .collect();
            assert_eq!(natives.len(), 1, "{os:?}");
            assert!(natives[0].url.starts_with("https://maven.legacyfabric.net/org/lwjgl/lwjgl/lwjgl-platform/2.9.4+legacyfabric.17/"));
            assert!(
                !libs.iter().any(|l| l.path.contains("nightly")),
                "{os:?}: LWJGL antigo sobrou"
            );
        }
    }

    #[test]
    fn no_duplicate_paths() {
        for id in [
            "1.7.10", "1.8.9", "1.12.2", "1.16.5", "1.20.1", "1.21.1", "1.21.11", "26.3",
        ] {
            for os in [OsName::Windows, OsName::Osx, OsName::Linux] {
                let libs = resolve_libraries(&fixture(id), &Platform::new(os, Arch::X86_64));
                let unique: HashSet<_> = libs.iter().map(|l| &l.path).collect();
                assert_eq!(unique.len(), libs.len(), "{id} {os:?}");
                assert!(libs.iter().all(|l| l.url.starts_with("https://")), "{id}");
            }
        }
    }
}
