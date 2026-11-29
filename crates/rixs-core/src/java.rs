//! Gerenciador de Java: encontra Javas instalados e baixa o runtime certo para cada versão.
//!
//! Ordem de fontes para baixar: runtimes oficiais da Mojang → Adoptium (Temurin) → Azul Zulu
//! (só para Java 8 em Mac com Apple Silicon, que nenhum dos dois primeiros oferece).

use crate::download::{DownloadOptions, DownloadTask, download_all};
use crate::fsutil::{sha1_bytes, write_atomic};
use crate::platform::{Arch, OsName, Platform};
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, HashSet};
use std::path::{Path, PathBuf};

pub const MOJANG_RUNTIMES_URL: &str = "https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
const MARKER: &str = ".rixs-runtime.json";

/// Um Java encontrado no computador ou baixado pelo launcher.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct JavaInstall {
    /// Executável (`java`, ou `javaw.exe` no Windows).
    pub path: PathBuf,
    pub version: String,
    pub major: u32,
    /// Arquitetura informada pelo próprio Java (`amd64`, `aarch64`...).
    pub arch: String,
}

/// Versão principal a partir de `java.version`: `1.8.0_202` → 8, `21.0.7` → 21.
#[must_use]
pub fn parse_major(version: &str) -> Option<u32> {
    let mut parts = version.split(['.', '_', '-', '+']);
    let first: u32 = parts.next()?.parse().ok()?;
    if first == 1 {
        parts.next()?.parse().ok()
    } else {
        Some(first)
    }
}

fn parse_properties(output: &str) -> BTreeMap<String, String> {
    output
        .lines()
        .filter_map(|l| l.trim().split_once(" = "))
        .map(|(k, v)| (k.trim().to_owned(), v.trim().to_owned()))
        .collect()
}

/// Roda o Java para descobrir versão e arquitetura.
pub async fn probe(path: &Path) -> Option<JavaInstall> {
    let output = tokio::process::Command::new(path)
        .args(["-XshowSettings:properties", "-version"])
        .env_remove("JAVA_TOOL_OPTIONS")
        .env_remove("_JAVA_OPTIONS")
        .output()
        .await
        .ok()?;
    let text = String::from_utf8_lossy(&output.stderr);
    let props = parse_properties(&text);
    let version = props.get("java.version")?.clone();
    Some(JavaInstall {
        path: path.to_path_buf(),
        major: parse_major(&version)?,
        version,
        arch: props.get("os.arch").cloned().unwrap_or_default(),
    })
}

fn exe_name() -> &'static str {
    if cfg!(windows) { "javaw.exe" } else { "java" }
}

/// Lugares comuns onde Javas ficam instalados.
fn candidate_paths() -> Vec<PathBuf> {
    let mut out = Vec::new();
    let exe = exe_name();
    if let Some(home) = std::env::var_os("JAVA_HOME") {
        out.push(PathBuf::from(home).join("bin").join(exe));
    }
    if let Some(path) = std::env::var_os("PATH") {
        for dir in std::env::split_paths(&path) {
            out.push(dir.join(exe));
        }
    }
    let mut roots: Vec<PathBuf> = vec![
        "/usr/lib/jvm".into(),
        "/usr/lib64/jvm".into(),
        "/opt/java".into(),
        "/Library/Java/JavaVirtualMachines".into(),
    ];
    if let Some(home) = dirs::home_dir() {
        roots.push(home.join(".sdkman/candidates/java"));
        roots.push(home.join(".jdks"));
        roots.push(home.join("Library/Java/JavaVirtualMachines"));
    }
    for base in ["C:\\Program Files", "C:\\Program Files (x86)"] {
        for vendor in [
            "Java",
            "Eclipse Adoptium",
            "Zulu",
            "Microsoft",
            "BellSoft",
            "Amazon Corretto",
        ] {
            roots.push(Path::new(base).join(vendor));
        }
    }
    for root in roots {
        let Ok(entries) = std::fs::read_dir(&root) else {
            continue;
        };
        for entry in entries.flatten() {
            let dir = entry.path();
            out.push(dir.join("bin").join(exe));
            out.push(dir.join("Contents/Home/bin").join(exe));
        }
    }
    out
}

/// Procura Javas instalados no computador.
pub async fn detect_installed() -> Vec<JavaInstall> {
    let mut seen = HashSet::new();
    let mut found = Vec::new();
    for candidate in candidate_paths() {
        if !candidate.is_file() {
            continue;
        }
        let canonical = std::fs::canonicalize(&candidate).unwrap_or(candidate.clone());
        if !seen.insert(canonical) {
            continue;
        }
        if let Some(java) = probe(&candidate).await {
            found.push(java);
        }
    }
    found.sort_by_key(|j| std::cmp::Reverse(j.major));
    found
}

/// Chave da plataforma no manifesto de runtimes da Mojang.
#[must_use]
pub fn mojang_platform_key(platform: &Platform) -> Option<&'static str> {
    Some(match (platform.os, platform.arch) {
        (OsName::Linux, Arch::X86_64) => "linux",
        (OsName::Linux, Arch::X86) => "linux-i386",
        (OsName::Osx, Arch::X86_64) => "mac-os",
        (OsName::Osx, Arch::Aarch64) => "mac-os-arm64",
        (OsName::Windows, Arch::X86_64) => "windows-x64",
        (OsName::Windows, Arch::X86) => "windows-x86",
        (OsName::Windows, Arch::Aarch64) => "windows-arm64",
        _ => return None,
    })
}

/// Acha o executável do Java dentro de uma pasta de runtime.
#[must_use]
pub fn find_java_executable(dir: &Path) -> Option<PathBuf> {
    let names: &[&str] = if cfg!(windows) {
        &["javaw.exe", "java.exe"]
    } else {
        &["java"]
    };
    let prefixes = ["", "jre.bundle/Contents/Home", "Contents/Home"];
    for prefix in prefixes {
        for name in names {
            let p = dir.join(prefix).join("bin").join(name);
            if p.is_file() {
                return Some(p);
            }
        }
    }
    // Arquivos do Adoptium/Azul às vezes vêm com uma pasta a mais.
    let entries = std::fs::read_dir(dir).ok()?;
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_dir() {
            continue;
        }
        for prefix in prefixes {
            for name in names {
                let candidate = path.join(prefix).join("bin").join(name);
                if candidate.is_file() {
                    return Some(candidate);
                }
            }
        }
    }
    None
}

#[derive(Debug, Serialize, Deserialize)]
struct Marker {
    component: String,
    version: String,
    source: String,
}

#[derive(Debug, thiserror::Error)]
pub enum JavaError {
    #[error("não há Java {major} disponível para este sistema")]
    Unavailable { major: u32 },
    #[error("erro de rede ao baixar o Java: {0}")]
    Http(#[from] reqwest::Error),
    #[error(transparent)]
    Download(#[from] crate::download::DownloadError),
    #[error("erro de disco: {0}")]
    Io(#[from] std::io::Error),
    #[error("manifesto de Java inválido: {0}")]
    Json(#[from] serde_json::Error),
    #[error("o Java baixado está corrompido (hash do manifesto não confere)")]
    Corrupted,
}

#[derive(Debug, Deserialize)]
struct RuntimeEntry {
    manifest: RuntimeManifestRef,
    version: RuntimeVersion,
}
#[derive(Debug, Deserialize)]
struct RuntimeManifestRef {
    sha1: String,
    url: String,
}
#[derive(Debug, Deserialize)]
struct RuntimeVersion {
    name: String,
}
#[derive(Debug, Deserialize)]
struct RuntimeFiles {
    files: BTreeMap<String, RuntimeFile>,
}
#[derive(Debug, Deserialize)]
struct RuntimeFile {
    #[serde(rename = "type")]
    kind: String,
    #[serde(default)]
    executable: bool,
    #[serde(default)]
    target: Option<String>,
    #[serde(default)]
    downloads: Option<RuntimeFileDownloads>,
}
#[derive(Debug, Deserialize)]
struct RuntimeFileDownloads {
    raw: crate::version::Download,
}

/// Garante que o runtime `component` (ex.: `java-runtime-delta`) esteja baixado em
/// `runtimes/<component>/` e devolve o executável do Java.
///
/// # Errors
/// Sem fonte disponível para a plataforma, erro de rede ou de disco.
pub async fn ensure_runtime(
    client: &reqwest::Client,
    runtimes_dir: &Path,
    component: &str,
    major: u32,
    platform: &Platform,
    options: &DownloadOptions,
) -> Result<PathBuf, JavaError> {
    let dir = runtimes_dir.join(component);
    if dir.join(MARKER).is_file()
        && let Some(java) = find_java_executable(&dir)
    {
        return Ok(java);
    }
    let source = match install_from_mojang(client, &dir, component, platform, options).await? {
        Some(version) => ("mojang", version),
        None => match install_from_adoptium(client, &dir, major, platform).await? {
            Some(version) => ("adoptium", version),
            None => match install_from_azul(client, &dir, major, platform).await? {
                Some(version) => ("azul", version),
                None => return Err(JavaError::Unavailable { major }),
            },
        },
    };
    let marker = Marker {
        component: component.to_owned(),
        version: source.1,
        source: source.0.to_owned(),
    };
    write_atomic(&dir.join(MARKER), &serde_json::to_vec_pretty(&marker)?)?;
    find_java_executable(&dir).ok_or(JavaError::Unavailable { major })
}

async fn install_from_mojang(
    client: &reqwest::Client,
    dir: &Path,
    component: &str,
    platform: &Platform,
    options: &DownloadOptions,
) -> Result<Option<String>, JavaError> {
    let Some(key) = mojang_platform_key(platform) else {
        return Ok(None);
    };
    let all: BTreeMap<String, BTreeMap<String, Vec<RuntimeEntry>>> = client
        .get(MOJANG_RUNTIMES_URL)
        .send()
        .await?
        .error_for_status()?
        .json()
        .await?;
    let Some(entry) = all
        .get(key)
        .and_then(|c| c.get(component))
        .and_then(|v| v.first())
    else {
        return Ok(None);
    };
    let bytes = client
        .get(&entry.manifest.url)
        .send()
        .await?
        .error_for_status()?
        .bytes()
        .await?;
    if !sha1_bytes(&bytes).eq_ignore_ascii_case(&entry.manifest.sha1) {
        return Err(JavaError::Corrupted);
    }
    let files: RuntimeFiles = serde_json::from_slice(&bytes)?;
    let mut tasks = Vec::new();
    let mut executables = Vec::new();
    let mut links = Vec::new();
    for (path, file) in &files.files {
        let target = dir.join(path);
        match file.kind.as_str() {
            "directory" => std::fs::create_dir_all(&target)?,
            "file" => {
                if let Some(d) = &file.downloads {
                    tasks.push(DownloadTask {
                        url: d.raw.url.clone(),
                        dest: target.clone(),
                        sha1: Some(d.raw.sha1.clone()),
                        size: Some(d.raw.size),
                    });
                }
                if file.executable {
                    executables.push(target);
                }
            }
            "link" => {
                if let Some(t) = &file.target {
                    links.push((target, t.clone()));
                }
            }
            _ => {}
        }
    }
    download_all(client, tasks, options).await?;
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        for exe in executables {
            std::fs::set_permissions(&exe, std::fs::Permissions::from_mode(0o755))?;
        }
        for (link, target) in links {
            if std::fs::symlink_metadata(&link).is_err() {
                if let Some(parent) = link.parent() {
                    std::fs::create_dir_all(parent)?;
                }
                std::os::unix::fs::symlink(target, &link)?;
            }
        }
    }
    #[cfg(not(unix))]
    let _ = (executables, links);
    Ok(Some(entry.version.name.clone()))
}

fn adoptium_names(platform: &Platform) -> Option<(&'static str, &'static str)> {
    let os = match platform.os {
        OsName::Linux => "linux",
        OsName::Osx => "mac",
        OsName::Windows => "windows",
    };
    let arch = match platform.arch {
        Arch::X86_64 => "x64",
        Arch::X86 => "x32",
        Arch::Aarch64 => "aarch64",
    };
    Some((os, arch))
}

async fn install_from_adoptium(
    client: &reqwest::Client,
    dir: &Path,
    major: u32,
    platform: &Platform,
) -> Result<Option<String>, JavaError> {
    let Some((os, arch)) = adoptium_names(platform) else {
        return Ok(None);
    };
    let url = format!(
        "https://api.adoptium.net/v3/binary/latest/{major}/ga/{os}/{arch}/jre/hotspot/normal/eclipse"
    );
    let response = client.get(&url).send().await?;
    if response.status() == reqwest::StatusCode::NOT_FOUND {
        return Ok(None);
    }
    let final_url = response.url().to_string();
    let bytes = response.error_for_status()?.bytes().await?;
    extract_archive(&bytes, &final_url, dir)?;
    Ok(Some(format!("temurin-{major}")))
}

#[derive(Debug, Deserialize)]
struct AzulPackage {
    download_url: String,
    name: String,
}

async fn install_from_azul(
    client: &reqwest::Client,
    dir: &Path,
    major: u32,
    platform: &Platform,
) -> Result<Option<String>, JavaError> {
    if !(platform.os == OsName::Osx && platform.arch == Arch::Aarch64) {
        return Ok(None);
    }
    let url = format!(
        "https://api.azul.com/metadata/v1/zulu/packages/?java_version={major}&os=macos&arch=aarch64&archive_type=zip&java_package_type=jre&javafx_bundled=false&latest=true&availability_types=CA"
    );
    let packages: Vec<AzulPackage> = client
        .get(&url)
        .send()
        .await?
        .error_for_status()?
        .json()
        .await?;
    let Some(pkg) = packages.first() else {
        return Ok(None);
    };
    let bytes = client
        .get(&pkg.download_url)
        .send()
        .await?
        .error_for_status()?
        .bytes()
        .await?;
    extract_archive(&bytes, &pkg.download_url, dir)?;
    Ok(Some(pkg.name.clone()))
}

/// Extrai `.zip` ou `.tar.gz`, tirando a pasta de cima se todo o conteúdo estiver dentro dela.
fn extract_archive(bytes: &[u8], name_hint: &str, dir: &Path) -> Result<(), JavaError> {
    std::fs::create_dir_all(dir)?;
    let is_zip = bytes.starts_with(b"PK") || name_hint.ends_with(".zip");
    if is_zip {
        let mut archive = zip::ZipArchive::new(std::io::Cursor::new(bytes))
            .map_err(|e| std::io::Error::other(e.to_string()))?;
        for i in 0..archive.len() {
            let mut file = archive
                .by_index(i)
                .map_err(|e| std::io::Error::other(e.to_string()))?;
            let Some(rel) = file.enclosed_name() else {
                continue;
            };
            let rel: PathBuf = rel.components().skip(1).collect();
            if rel.as_os_str().is_empty() {
                continue;
            }
            let out = dir.join(rel);
            if file.is_dir() {
                std::fs::create_dir_all(&out)?;
            } else {
                if let Some(p) = out.parent() {
                    std::fs::create_dir_all(p)?;
                }
                let mut dest = std::fs::File::create(&out)?;
                std::io::copy(&mut file, &mut dest)?;
                #[cfg(unix)]
                if let Some(mode) = file.unix_mode() {
                    use std::os::unix::fs::PermissionsExt;
                    std::fs::set_permissions(&out, std::fs::Permissions::from_mode(mode))?;
                }
            }
        }
    } else {
        let decoder = flate2::read::GzDecoder::new(std::io::Cursor::new(bytes));
        let mut archive = tar::Archive::new(decoder);
        for entry in archive.entries()? {
            let mut entry = entry?;
            let path = entry.path()?.into_owned();
            let rel: PathBuf = path.components().skip(1).collect();
            if rel.as_os_str().is_empty()
                || rel
                    .components()
                    .any(|c| matches!(c, std::path::Component::ParentDir))
            {
                continue;
            }
            let out = dir.join(rel);
            if let Some(p) = out.parent() {
                std::fs::create_dir_all(p)?;
            }
            entry.unpack(&out)?;
        }
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_major_versions() {
        assert_eq!(parse_major("1.8.0_202"), Some(8));
        assert_eq!(parse_major("17.0.15"), Some(17));
        assert_eq!(parse_major("21"), Some(21));
        assert_eq!(parse_major("25-ea"), Some(25));
        assert_eq!(parse_major("abc"), None);
    }

    #[test]
    fn parses_properties_output() {
        let out = "Property settings:\n    java.version = 21.0.7\n    os.arch = amd64\n";
        let p = parse_properties(out);
        assert_eq!(p["java.version"], "21.0.7");
        assert_eq!(p["os.arch"], "amd64");
    }

    #[test]
    fn platform_keys() {
        let key = |os, arch| mojang_platform_key(&Platform::new(os, arch));
        assert_eq!(key(OsName::Windows, Arch::X86_64), Some("windows-x64"));
        assert_eq!(key(OsName::Osx, Arch::Aarch64), Some("mac-os-arm64"));
        assert_eq!(key(OsName::Linux, Arch::Aarch64), None);
    }

    #[test]
    fn finds_executable_in_common_layouts() {
        let exe = if cfg!(windows) { "javaw.exe" } else { "java" };
        for layout in [
            "bin",
            "jre.bundle/Contents/Home/bin",
            "jdk8u402-b06-jre/Contents/Home/bin",
            "jdk-21.0.2+13-jre/bin",
        ] {
            let dir = tempfile::tempdir().unwrap();
            let bin = dir.path().join(layout);
            std::fs::create_dir_all(&bin).unwrap();
            std::fs::write(bin.join(exe), b"").unwrap();
            assert_eq!(
                find_java_executable(dir.path()),
                Some(bin.join(exe)),
                "{layout}"
            );
        }
        assert_eq!(
            find_java_executable(tempfile::tempdir().unwrap().path()),
            None
        );
    }

    #[test]
    fn extracts_tar_gz_stripping_top_folder() {
        let mut tar_bytes = Vec::new();
        {
            let gz = flate2::write::GzEncoder::new(&mut tar_bytes, flate2::Compression::fast());
            let mut builder = tar::Builder::new(gz);
            let mut header = tar::Header::new_gnu();
            header.set_size(2);
            header.set_mode(0o755);
            header.set_cksum();
            builder
                .append_data(&mut header, "jdk-21-jre/bin/java", &b"hi"[..])
                .unwrap();
            builder.into_inner().unwrap().finish().unwrap();
        }
        let dir = tempfile::tempdir().unwrap();
        extract_archive(&tar_bytes, "x.tar.gz", dir.path()).unwrap();
        assert_eq!(std::fs::read(dir.path().join("bin/java")).unwrap(), b"hi");
    }

    #[tokio::test]
    async fn probes_a_real_java_when_available() {
        let Some(java) = detect_installed().await.into_iter().next() else {
            return; // Máquina sem Java: nada a testar.
        };
        assert!(java.major >= 8);
        assert!(!java.version.is_empty());
    }
}
