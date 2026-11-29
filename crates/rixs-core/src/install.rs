//! Instala uma versão: JSON (com herança), jar do jogo, bibliotecas, assets, config de log e Java.
//! Tudo vem dos servidores oficiais, direto para a máquina do usuário.

use crate::assets::AssetIndex;
use crate::download::{DownloadError, DownloadOptions, DownloadTask, download_all};
use crate::fsutil::{sha1_bytes, write_atomic};
use crate::java::{self, JavaError};
use crate::library::{ResolvedLibrary, resolve_libraries};
use crate::manifest::{ManifestError, VersionManifest};
use crate::paths::DataDirs;
use crate::platform::Platform;
use crate::version::{ResolveError, VersionJson};
use std::path::PathBuf;

/// Etapas mostradas na interface.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Stage {
    /// Lendo as informações da versão.
    Metadata,
    /// Baixando jogo, bibliotecas e assets.
    Files,
    /// Baixando o Java.
    Java,
    /// Preparando os assets de versões antigas.
    Finishing,
}

impl Stage {
    /// Texto simples em português para a interface.
    #[must_use]
    pub const fn label_pt(self) -> &'static str {
        match self {
            Self::Metadata => "Lendo informações da versão",
            Self::Files => "Baixando arquivos do jogo",
            Self::Java => "Baixando o Java",
            Self::Finishing => "Preparando o jogo",
        }
    }
}

#[derive(Debug, thiserror::Error)]
pub enum InstallError {
    #[error(transparent)]
    Manifest(#[from] ManifestError),
    #[error(transparent)]
    Resolve(#[from] ResolveError),
    #[error(transparent)]
    Download(#[from] DownloadError),
    #[error(transparent)]
    Java(#[from] JavaError),
    #[error("erro de rede: {0}")]
    Http(#[from] reqwest::Error),
    #[error("arquivo de versão inválido: {0}")]
    Json(#[from] serde_json::Error),
    #[error("erro de disco: {0}")]
    Io(#[from] std::io::Error),
    #[error("o arquivo da versão {0} está corrompido (hash não confere)")]
    Corrupted(String),
    #[error("a versão {0} não tem o jar do jogo")]
    NoClientJar(String),
}

/// Resultado de uma instalação, pronto para montar o comando.
#[derive(Debug, Clone)]
pub struct InstalledVersion {
    pub version: VersionJson,
    pub libraries: Vec<ResolvedLibrary>,
    pub client_jar: PathBuf,
    pub asset_index: Option<AssetIndex>,
    pub logging_config: Option<PathBuf>,
    pub java: PathBuf,
}

pub struct Installer {
    pub client: reqwest::Client,
    pub dirs: DataDirs,
    pub platform: Platform,
    pub options: DownloadOptions,
}

impl Installer {
    #[must_use]
    pub fn new(dirs: DataDirs, options: DownloadOptions) -> Self {
        Self {
            client: crate::http::client(),
            dirs,
            platform: Platform::current(),
            options,
        }
    }

    /// Garante que o JSON da versão (e de todas as versões de onde ela herda) esteja no disco.
    async fn ensure_version_json(&self, id: &str) -> Result<VersionJson, InstallError> {
        let mut manifest: Option<VersionManifest> = None;
        let mut current = id.to_owned();
        let mut first: Option<VersionJson> = None;
        loop {
            let path = self.dirs.version_json(&current);
            let json = match std::fs::read_to_string(&path) {
                Ok(text) => VersionJson::from_json(&text)?,
                Err(_) => {
                    if manifest.is_none() {
                        manifest = Some(
                            VersionManifest::fetch(&self.client, &self.dirs.meta())
                                .await?
                                .0,
                        );
                    }
                    let entry = manifest
                        .as_ref()
                        .map(|m| m.find(&current))
                        .transpose()?
                        .cloned();
                    let Some(entry) = entry else {
                        unreachable!("manifesto carregado acima")
                    };
                    let bytes = self
                        .client
                        .get(&entry.url)
                        .send()
                        .await?
                        .error_for_status()?
                        .bytes()
                        .await?;
                    if !sha1_bytes(&bytes).eq_ignore_ascii_case(&entry.sha1) {
                        return Err(InstallError::Corrupted(current));
                    }
                    write_atomic(&path, &bytes)?;
                    VersionJson::from_json(std::str::from_utf8(&bytes).unwrap_or_default())?
                }
            };
            let parent = json.inherits_from.clone();
            if first.is_none() {
                first = Some(json);
            }
            match parent {
                Some(p) => current = p,
                None => break,
            }
        }
        let Some(first) = first else {
            unreachable!("o laço lê ao menos uma versão")
        };
        let dirs = self.dirs.clone();
        Ok(first.resolve(|parent| {
            std::fs::read_to_string(dirs.version_json(parent))
                .map_err(|e| Box::new(e) as Box<dyn std::error::Error + Send + Sync>)
                .and_then(|t| VersionJson::from_json(&t).map_err(|e| Box::new(e) as _))
                .map_err(BoxedError)
        })?)
    }

    /// Instala tudo que a versão precisa. `on_stage` é chamado a cada etapa.
    ///
    /// # Errors
    /// [`InstallError`] com a causa (rede, disco, hash...).
    pub async fn install(
        &self,
        id: &str,
        mut on_stage: impl FnMut(Stage),
    ) -> Result<InstalledVersion, InstallError> {
        on_stage(Stage::Metadata);
        let version = self.ensure_version_json(id).await?;
        let libraries = resolve_libraries(&version, &self.platform);
        let jar_id = version.jar_id().to_owned();
        let client_jar = self.dirs.version_jar(&jar_id);

        let mut tasks: Vec<DownloadTask> = Vec::new();
        let client_download = version
            .downloads
            .as_ref()
            .and_then(|d| d.client.clone())
            .ok_or_else(|| InstallError::NoClientJar(jar_id.clone()))?;
        tasks.push(DownloadTask {
            url: client_download.url,
            dest: client_jar.clone(),
            sha1: Some(client_download.sha1),
            size: Some(client_download.size),
        });
        let libs_dir = self.dirs.libraries();
        tasks.extend(libraries.iter().map(|l| DownloadTask {
            url: l.url.clone(),
            dest: libs_dir.join(&l.path),
            sha1: l.sha1.clone(),
            size: l.size,
        }));

        let logging_config = version
            .logging
            .as_ref()
            .and_then(|l| l.client.as_ref())
            .map(|c| {
                let dest = self.dirs.assets().join("log_configs").join(&c.file.id);
                tasks.push(DownloadTask {
                    url: c.file.url.clone(),
                    dest: dest.clone(),
                    sha1: Some(c.file.sha1.clone()),
                    size: Some(c.file.size),
                });
                dest
            });

        // O índice de assets é pequeno e precisa vir antes dos objetos.
        let asset_index = match &version.asset_index {
            Some(index_ref) => {
                let index_path = self
                    .dirs
                    .assets()
                    .join("indexes")
                    .join(format!("{}.json", index_ref.id));
                download_all(
                    &self.client,
                    vec![DownloadTask {
                        url: index_ref.url.clone(),
                        dest: index_path.clone(),
                        sha1: Some(index_ref.sha1.clone()),
                        size: Some(index_ref.size),
                    }],
                    &self.options,
                )
                .await?;
                let index: AssetIndex =
                    serde_json::from_str(&std::fs::read_to_string(&index_path)?)?;
                tasks.extend(index.download_tasks(&self.dirs.assets()));
                Some(index)
            }
            None => None,
        };

        on_stage(Stage::Files);
        download_all(&self.client, tasks, &self.options).await?;

        on_stage(Stage::Java);
        let java_version = version
            .java_version
            .clone()
            .unwrap_or(crate::version::JavaVersion {
                component: "jre-legacy".into(),
                major_version: 8,
            });
        let java = java::ensure_runtime(
            &self.client,
            &self.dirs.runtimes(),
            &java_version.component,
            java_version.major_version,
            &self.platform,
            &self.options,
        )
        .await?;

        on_stage(Stage::Finishing);
        Ok(InstalledVersion {
            version,
            libraries,
            client_jar,
            asset_index,
            logging_config,
            java,
        })
    }
}

/// Adaptador para erros de carga dentro de `VersionJson::resolve`.
#[derive(Debug)]
struct BoxedError(Box<dyn std::error::Error + Send + Sync>);

impl std::fmt::Display for BoxedError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        self.0.fmt(f)
    }
}

impl std::error::Error for BoxedError {}
