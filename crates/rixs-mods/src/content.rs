//! Mods e resource packs de um perfil.
//!
//! - Mods ficam em `mods/` (desligados com o sufixo `.disabled`).
//! - Resource packs ficam em `resourcepacks/`; os ligados e a ordem vão no `options.txt`.
//! - `rixs-content.json` guarda de onde veio cada arquivo (projeto e versão do Modrinth) e as
//!   versões anteriores, para poder reverter.

use crate::ModsError;
use crate::modrinth::{DependencyType, Modrinth, ProjectKind, Version};
use base64::Engine;
use rixs_core::download::{DownloadOptions, DownloadTask, download_all};
use rixs_core::fsutil::{sha1_file, write_atomic};
use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet, VecDeque};
use std::io::Read;
use std::path::{Path, PathBuf};

const MANIFEST: &str = "rixs-content.json";
const DISABLED: &str = ".disabled";

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct InstalledItem {
    pub kind: ProjectKind,
    /// Nome do arquivo sem `.disabled`.
    pub file_name: String,
    pub project_id: Option<String>,
    pub version_id: Option<String>,
    pub title: String,
    pub version_number: Option<String>,
    pub icon_url: Option<String>,
    pub sha1: String,
    /// Versões anteriores (ids do Modrinth), da mais antiga para a mais nova.
    #[serde(default)]
    pub previous_versions: Vec<String>,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct Manifest {
    schema_version: u32,
    items: Vec<InstalledItem>,
}

/// Um item como a interface mostra.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ContentEntry {
    pub kind: ProjectKind,
    pub file_name: String,
    pub title: String,
    pub enabled: bool,
    pub size: u64,
    pub project_id: Option<String>,
    pub version_number: Option<String>,
    pub icon_url: Option<String>,
    /// Imagem `pack.png` do resource pack (data URL).
    pub pack_icon: Option<String>,
    pub description: Option<String>,
    pub can_revert: bool,
}

/// Por que um item entra no plano de instalação.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub enum PlanReason {
    Requested,
    Dependency,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PlanItem {
    pub project_id: String,
    pub title: String,
    pub icon_url: Option<String>,
    pub version: Version,
    pub reason: PlanReason,
}

/// O que vai ser instalado (para o usuário confirmar).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct InstallPlan {
    pub kind: ProjectKind,
    pub items: Vec<PlanItem>,
    /// Projetos instalados que são incompatíveis com algo do plano.
    pub conflicts: Vec<String>,
    /// Dependências opcionais sugeridas (títulos).
    pub optional: Vec<String>,
}

/// Atualização disponível.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct UpdateInfo {
    pub file_name: String,
    pub title: String,
    pub current: Option<String>,
    pub latest: Version,
}

pub struct ContentManager {
    pub game_dir: PathBuf,
    pub modrinth: Modrinth,
    pub options: DownloadOptions,
}

fn folder(kind: ProjectKind) -> &'static str {
    match kind {
        ProjectKind::ResourcePack => "resourcepacks",
        _ => "mods",
    }
}

fn strip_disabled(name: &str) -> &str {
    name.strip_suffix(DISABLED).unwrap_or(name)
}

/// Nome de arquivo seguro (sem pastas).
fn safe_file_name(name: &str) -> Result<String, ModsError> {
    let base = Path::new(name)
        .file_name()
        .and_then(|n| n.to_str())
        .filter(|n| !n.is_empty() && *n != "." && *n != "..")
        .ok_or_else(|| ModsError::Invalid(format!("nome de arquivo inválido: {name}")))?;
    Ok(base.to_owned())
}

impl ContentManager {
    #[must_use]
    pub fn new(game_dir: impl Into<PathBuf>, modrinth: Modrinth, options: DownloadOptions) -> Self {
        Self {
            game_dir: game_dir.into(),
            modrinth,
            options,
        }
    }

    fn dir(&self, kind: ProjectKind) -> PathBuf {
        self.game_dir.join(folder(kind))
    }

    fn load(&self) -> Manifest {
        std::fs::read_to_string(self.game_dir.join(MANIFEST))
            .ok()
            .and_then(|t| serde_json::from_str(&t).ok())
            .unwrap_or(Manifest {
                schema_version: 1,
                items: Vec::new(),
            })
    }

    fn save(&self, m: &Manifest) -> Result<(), ModsError> {
        let text = serde_json::to_string_pretty(m).map_err(|_| ModsError::Json("manifesto"))?;
        write_atomic(&self.game_dir.join(MANIFEST), text.as_bytes())?;
        Ok(())
    }

    /// Arquivos no disco: (nome sem `.disabled`, caminho real, ligado?).
    fn files(&self, kind: ProjectKind) -> Vec<(String, PathBuf, bool)> {
        let Ok(entries) = std::fs::read_dir(self.dir(kind)) else {
            return Vec::new();
        };
        let mut out = Vec::new();
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            let path = entry.path();
            let ok = match kind {
                ProjectKind::ResourcePack => {
                    path.is_dir() || name.ends_with(".zip") || name.ends_with(".zip.disabled")
                }
                _ => name.ends_with(".jar") || name.ends_with(".jar.disabled"),
            };
            if ok {
                out.push((
                    strip_disabled(&name).to_owned(),
                    path,
                    !name.ends_with(DISABLED),
                ));
            }
        }
        out.sort_by_key(|f| f.0.to_lowercase());
        out
    }

    /// Lista o conteúdo de um tipo. Resource packs vêm na ordem do `options.txt` (ligados primeiro).
    ///
    /// # Errors
    /// Erro de disco.
    pub fn list(&self, kind: ProjectKind) -> Result<Vec<ContentEntry>, ModsError> {
        let manifest = self.load();
        let order = if kind == ProjectKind::ResourcePack {
            self.resource_pack_order()
        } else {
            Vec::new()
        };
        let mut out = Vec::new();
        for (name, path, file_enabled) in self.files(kind) {
            let item = manifest
                .items
                .iter()
                .find(|i| i.kind == kind && i.file_name == name);
            let size = if path.is_dir() {
                0
            } else {
                std::fs::metadata(&path).map_or(0, |m| m.len())
            };
            let (pack_icon, description) = if kind == ProjectKind::ResourcePack {
                pack_info(&path)
            } else {
                (None, None)
            };
            let enabled = if kind == ProjectKind::ResourcePack {
                order.contains(&name)
            } else {
                file_enabled
            };
            out.push(ContentEntry {
                kind,
                title: item.map_or_else(
                    || {
                        name.trim_end_matches(".jar")
                            .trim_end_matches(".zip")
                            .to_owned()
                    },
                    |i| i.title.clone(),
                ),
                file_name: name,
                enabled,
                size,
                project_id: item.and_then(|i| i.project_id.clone()),
                version_number: item.and_then(|i| i.version_number.clone()),
                icon_url: item.and_then(|i| i.icon_url.clone()),
                pack_icon,
                description,
                can_revert: item.is_some_and(|i| !i.previous_versions.is_empty()),
            });
        }
        if kind == ProjectKind::ResourcePack {
            out.sort_by_key(|e| {
                order
                    .iter()
                    .position(|o| *o == e.file_name)
                    .unwrap_or(usize::MAX)
            });
        }
        Ok(out)
    }

    /// Descobre no Modrinth (pelo SHA-1) os arquivos colocados à mão na pasta.
    /// Devolve quantos foram identificados.
    ///
    /// # Errors
    /// Rede ou disco.
    pub async fn identify_unknown(&self, kind: ProjectKind) -> Result<usize, ModsError> {
        let mut manifest = self.load();
        let mut unknown: HashMap<String, String> = HashMap::new();
        for (name, path, _) in self.files(kind) {
            if path.is_dir()
                || manifest
                    .items
                    .iter()
                    .any(|i| i.kind == kind && i.file_name == name)
            {
                continue;
            }
            unknown.insert(sha1_file(&path)?, name);
        }
        if unknown.is_empty() {
            return Ok(0);
        }
        let hashes: Vec<String> = unknown.keys().cloned().collect();
        let found = self.modrinth.versions_by_hash(&hashes).await?;
        let ids: Vec<String> = found
            .values()
            .map(|v| v.project_id.clone())
            .collect::<HashSet<_>>()
            .into_iter()
            .collect();
        let projects: HashMap<String, crate::modrinth::Project> = self
            .modrinth
            .projects(&ids)
            .await?
            .into_iter()
            .map(|p| (p.id.clone(), p))
            .collect();
        let mut count = 0;
        for (sha1, name) in unknown {
            let Some(v) = found.get(&sha1) else { continue };
            let project = projects.get(&v.project_id);
            manifest.items.push(InstalledItem {
                kind,
                file_name: name,
                project_id: Some(v.project_id.clone()),
                version_id: Some(v.id.clone()),
                title: project.map_or_else(|| v.name.clone(), |p| p.title.clone()),
                version_number: Some(v.version_number.clone()),
                icon_url: project.and_then(|p| p.icon_url.clone()),
                sha1,
                previous_versions: Vec::new(),
            });
            count += 1;
        }
        self.save(&manifest)?;
        Ok(count)
    }

    async fn best_version(&self, project: &str, kind: ProjectKind) -> Result<Version, ModsError> {
        self.modrinth
            .versions(project, kind)
            .await?
            .into_iter()
            .next()
            .ok_or_else(|| ModsError::NoCompatibleVersion {
                project: project.to_owned(),
                loader: if kind == ProjectKind::Mod {
                    "Legacy Fabric".into()
                } else {
                    "resource pack".into()
                },
            })
    }

    /// Monta o plano: a versão escolhida (ou a mais nova) e as dependências obrigatórias
    /// que ainda não estão instaladas, com os conflitos encontrados.
    ///
    /// # Errors
    /// Rede ou nenhuma versão compatível com a 1.8.9.
    pub async fn plan_install(
        &self,
        project: &str,
        kind: ProjectKind,
        version_id: Option<&str>,
    ) -> Result<InstallPlan, ModsError> {
        let manifest = self.load();
        let installed: HashSet<String> = manifest
            .items
            .iter()
            .filter_map(|i| i.project_id.clone())
            .collect();
        let mut queue: VecDeque<(String, Option<String>, PlanReason)> = VecDeque::from([(
            project.to_owned(),
            version_id.map(str::to_owned),
            PlanReason::Requested,
        )]);
        let mut seen: HashSet<String> = HashSet::new();
        let mut planned: Vec<(Version, PlanReason)> = Vec::new();
        let mut incompatible: HashSet<String> = HashSet::new();
        let mut optional: HashSet<String> = HashSet::new();
        while let Some((pid, vid, reason)) = queue.pop_front() {
            if !seen.insert(pid.clone()) {
                continue;
            }
            let version = match &vid {
                Some(v) => self.modrinth.version(v).await?,
                None => self.best_version(&pid, kind).await?,
            };
            for dep in &version.dependencies {
                let Some(dep_project) = dep.project_id.clone() else {
                    continue;
                };
                match dep.dependency_type {
                    DependencyType::Required if !installed.contains(&dep_project) => {
                        queue.push_back((
                            dep_project,
                            dep.version_id.clone(),
                            PlanReason::Dependency,
                        ));
                    }
                    DependencyType::Incompatible if installed.contains(&dep_project) => {
                        incompatible.insert(dep_project);
                    }
                    DependencyType::Optional if !installed.contains(&dep_project) => {
                        optional.insert(dep_project);
                    }
                    _ => {}
                }
            }
            planned.push((version, reason));
        }
        let mut ids: Vec<String> = planned.iter().map(|(v, _)| v.project_id.clone()).collect();
        ids.extend(optional.iter().cloned());
        let projects: HashMap<String, crate::modrinth::Project> = self
            .modrinth
            .projects(&ids)
            .await?
            .into_iter()
            .map(|p| (p.id.clone(), p))
            .collect();
        let title = |id: &str| {
            projects
                .get(id)
                .map_or_else(|| id.to_owned(), |p| p.title.clone())
        };
        let conflicts = manifest
            .items
            .iter()
            .filter(|i| {
                i.project_id
                    .as_ref()
                    .is_some_and(|p| incompatible.contains(p))
            })
            .map(|i| i.title.clone())
            .collect();
        Ok(InstallPlan {
            kind,
            items: planned
                .into_iter()
                .map(|(version, reason)| PlanItem {
                    title: title(&version.project_id),
                    icon_url: projects
                        .get(&version.project_id)
                        .and_then(|p| p.icon_url.clone()),
                    project_id: version.project_id.clone(),
                    version,
                    reason,
                })
                .collect(),
            conflicts,
            optional: optional.iter().map(|id| title(id)).collect(),
        })
    }

    /// Baixa e instala tudo do plano. Se o projeto já estava instalado, troca o arquivo e guarda
    /// a versão anterior para poder reverter.
    ///
    /// # Errors
    /// Download (hash errado, rede) ou disco.
    pub async fn apply(&self, plan: &InstallPlan) -> Result<Vec<String>, ModsError> {
        let dir = self.dir(plan.kind);
        std::fs::create_dir_all(&dir)?;
        let mut tasks = Vec::new();
        let mut files = Vec::new();
        for item in &plan.items {
            let file = item.version.primary_file().ok_or_else(|| {
                ModsError::Invalid(format!("{} não tem arquivo para baixar", item.title))
            })?;
            let name = safe_file_name(&file.filename)?;
            tasks.push(DownloadTask {
                url: file.url.clone(),
                dest: dir.join(&name),
                sha1: Some(file.hashes.sha1.clone()),
                size: Some(file.size),
            });
            files.push((item, name, file.hashes.sha1.clone()));
        }
        download_all(&self.modrinth.http, tasks, &self.options).await?;

        let mut manifest = self.load();
        let mut installed = Vec::new();
        for (item, name, sha1) in files {
            let mut previous = Vec::new();
            if let Some(pos) = manifest.items.iter().position(|i| {
                i.project_id.as_deref() == Some(&item.project_id) && i.kind == plan.kind
            }) {
                let old = manifest.items.remove(pos);
                previous = old.previous_versions.clone();
                if let Some(v) = &old.version_id
                    && *v != item.version.id
                {
                    previous.push(v.clone());
                }
                if old.file_name != name {
                    for candidate in [
                        dir.join(&old.file_name),
                        dir.join(format!("{}{DISABLED}", old.file_name)),
                    ] {
                        if candidate.is_file() {
                            std::fs::remove_file(candidate)?;
                        }
                    }
                }
            }
            manifest
                .items
                .retain(|i| !(i.kind == plan.kind && i.file_name == name));
            manifest.items.push(InstalledItem {
                kind: plan.kind,
                file_name: name.clone(),
                project_id: Some(item.project_id.clone()),
                version_id: Some(item.version.id.clone()),
                title: item.title.clone(),
                version_number: Some(item.version.version_number.clone()),
                icon_url: item.icon_url.clone(),
                sha1,
                previous_versions: previous,
            });
            installed.push(name);
        }
        self.save(&manifest)?;
        if plan.kind == ProjectKind::ResourcePack {
            // Resource pack novo entra ligado, no topo da lista.
            let mut order = self.resource_pack_order();
            for name in installed.iter().rev() {
                order.retain(|o| o != name);
                order.insert(0, name.clone());
            }
            self.set_resource_pack_order(&order)?;
        }
        Ok(installed)
    }

    /// Liga ou desliga um mod (sufixo `.disabled`, sem apagar).
    ///
    /// # Errors
    /// Arquivo inexistente ou erro de disco.
    pub fn set_mod_enabled(&self, file_name: &str, enabled: bool) -> Result<(), ModsError> {
        let name = safe_file_name(file_name)?;
        let dir = self.dir(ProjectKind::Mod);
        let on = dir.join(&name);
        let off = dir.join(format!("{name}{DISABLED}"));
        match (enabled, on.exists(), off.exists()) {
            (true, false, true) => std::fs::rename(off, on)?,
            (false, true, false) => std::fs::rename(on, off)?,
            (_, false, false) => {
                return Err(ModsError::Invalid(format!(
                    "arquivo não encontrado: {name}"
                )));
            }
            _ => {}
        }
        Ok(())
    }

    /// Apaga um mod ou resource pack.
    ///
    /// # Errors
    /// Erro de disco.
    pub fn remove(&self, kind: ProjectKind, file_name: &str) -> Result<(), ModsError> {
        let name = safe_file_name(file_name)?;
        let dir = self.dir(kind);
        for path in [dir.join(&name), dir.join(format!("{name}{DISABLED}"))] {
            if path.is_dir() {
                std::fs::remove_dir_all(&path)?;
            } else if path.is_file() {
                std::fs::remove_file(&path)?;
            }
        }
        let mut manifest = self.load();
        manifest
            .items
            .retain(|i| !(i.kind == kind && i.file_name == name));
        self.save(&manifest)?;
        if kind == ProjectKind::ResourcePack {
            let order: Vec<String> = self
                .resource_pack_order()
                .into_iter()
                .filter(|o| *o != name)
                .collect();
            self.set_resource_pack_order(&order)?;
        }
        Ok(())
    }

    /// Procura versões mais novas de tudo que veio do Modrinth.
    ///
    /// # Errors
    /// Rede.
    pub async fn check_updates(&self, kind: ProjectKind) -> Result<Vec<UpdateInfo>, ModsError> {
        let manifest = self.load();
        let known: Vec<&InstalledItem> = manifest
            .items
            .iter()
            .filter(|i| i.kind == kind && i.version_id.is_some())
            .collect();
        let hashes: Vec<String> = known.iter().map(|i| i.sha1.clone()).collect();
        let latest = self.modrinth.latest_by_hash(&hashes, kind).await?;
        Ok(known
            .into_iter()
            .filter_map(|i| {
                let v = latest.get(&i.sha1)?;
                (Some(&v.id) != i.version_id.as_ref()).then(|| UpdateInfo {
                    file_name: i.file_name.clone(),
                    title: i.title.clone(),
                    current: i.version_number.clone(),
                    latest: v.clone(),
                })
            })
            .collect())
    }

    /// Volta para a versão anterior de um item.
    ///
    /// # Errors
    /// Sem versão anterior, rede ou disco.
    pub async fn revert(&self, kind: ProjectKind, file_name: &str) -> Result<(), ModsError> {
        let mut manifest = self.load();
        let pos = manifest
            .items
            .iter()
            .position(|i| i.kind == kind && i.file_name == file_name)
            .ok_or_else(|| ModsError::Invalid(format!("{file_name} não veio do Modrinth")))?;
        let previous_id = manifest.items[pos]
            .previous_versions
            .pop()
            .ok_or_else(|| ModsError::Invalid("não há versão anterior".into()))?;
        let rest = manifest.items[pos].previous_versions.clone();
        let item = manifest.items[pos].clone();
        let version = self.modrinth.version(&previous_id).await?;
        let plan = InstallPlan {
            kind,
            items: vec![PlanItem {
                project_id: version.project_id.clone(),
                title: item.title.clone(),
                icon_url: item.icon_url.clone(),
                version,
                reason: PlanReason::Requested,
            }],
            conflicts: Vec::new(),
            optional: Vec::new(),
        };
        self.apply(&plan).await?;
        // `apply` empurrou a versão de agora; numa reversão o histórico é o que sobrou.
        let mut manifest = self.load();
        if let Some(i) = manifest
            .items
            .iter_mut()
            .find(|i| i.project_id == item.project_id && i.kind == kind)
        {
            i.previous_versions = rest;
        }
        self.save(&manifest)
    }

    /// Copia um arquivo solto (arrastado para a janela) para a pasta certa.
    ///
    /// # Errors
    /// Tipo de arquivo não suportado ou erro de disco.
    pub fn add_local_file(&self, path: &Path) -> Result<ProjectKind, ModsError> {
        let name = safe_file_name(&path.to_string_lossy())?;
        let kind = if name.ends_with(".jar") {
            ProjectKind::Mod
        } else if name.ends_with(".zip") && zip_has(path, "pack.mcmeta") {
            ProjectKind::ResourcePack
        } else {
            return Err(ModsError::Invalid(format!(
                "{name} não é um mod (.jar) nem um resource pack (.zip)"
            )));
        };
        let dir = self.dir(kind);
        std::fs::create_dir_all(&dir)?;
        std::fs::copy(path, dir.join(&name))?;
        Ok(kind)
    }

    fn options_path(&self) -> PathBuf {
        self.game_dir.join("options.txt")
    }

    /// Resource packs ligados, na ordem do `options.txt` (o primeiro fica por cima).
    #[must_use]
    pub fn resource_pack_order(&self) -> Vec<String> {
        let Ok(text) = std::fs::read_to_string(self.options_path()) else {
            return Vec::new();
        };
        text.lines()
            .find_map(|l| l.strip_prefix("resourcePacks:"))
            .and_then(|v| serde_json::from_str::<Vec<String>>(v).ok())
            .map(|mut v| {
                // O options.txt da 1.8.9 lista do último aplicado para o primeiro.
                v.reverse();
                v
            })
            .unwrap_or_default()
    }

    /// Define quais resource packs ficam ligados e em que ordem (o primeiro fica por cima).
    ///
    /// # Errors
    /// Erro de disco.
    pub fn set_resource_pack_order(&self, order: &[String]) -> Result<(), ModsError> {
        let mut stored: Vec<String> = order.to_vec();
        stored.reverse();
        let line = format!(
            "resourcePacks:{}",
            serde_json::to_string(&stored).map_err(|_| ModsError::Json("options.txt"))?
        );
        let text = std::fs::read_to_string(self.options_path()).unwrap_or_default();
        let mut found = false;
        let mut lines: Vec<String> = text
            .lines()
            .map(|l| {
                if l.starts_with("resourcePacks:") {
                    found = true;
                    line.clone()
                } else {
                    l.to_owned()
                }
            })
            .collect();
        if !found {
            lines.push(line);
        }
        let mut out = lines.join("\n");
        out.push('\n');
        write_atomic(&self.options_path(), out.as_bytes())?;
        Ok(())
    }
}

fn zip_has(path: &Path, entry: &str) -> bool {
    std::fs::File::open(path)
        .ok()
        .and_then(|f| zip::ZipArchive::new(f).ok())
        .is_some_and(|mut z| z.by_name(entry).is_ok())
}

/// `pack.png` (como data URL) e a descrição do `pack.mcmeta`.
fn pack_info(path: &Path) -> (Option<String>, Option<String>) {
    let read = |entry: &str| -> Option<Vec<u8>> {
        if path.is_dir() {
            return std::fs::read(path.join(entry)).ok();
        }
        let mut zip = zip::ZipArchive::new(std::fs::File::open(path).ok()?).ok()?;
        let mut f = zip.by_name(entry).ok()?;
        if f.size() > 2 * 1024 * 1024 {
            return None;
        }
        let mut buf = Vec::new();
        f.read_to_end(&mut buf).ok()?;
        Some(buf)
    };
    let icon = read("pack.png").map(|b| {
        format!(
            "data:image/png;base64,{}",
            base64::engine::general_purpose::STANDARD.encode(b)
        )
    });
    let description = read("pack.mcmeta")
        .and_then(|b| serde_json::from_slice::<serde_json::Value>(&b).ok())
        .and_then(|v| {
            let d = &v["pack"]["description"];
            d.as_str()
                .map(str::to_owned)
                .or_else(|| d["text"].as_str().map(str::to_owned))
        });
    (icon, description)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::modrinth::tests::fixture;
    use crate::test_server::{Route, TestServer, serve};
    use std::io::Write;

    fn jar_bytes(seed: u8) -> Vec<u8> {
        vec![seed; 1000 + seed as usize]
    }

    struct Fixture {
        server: TestServer,
        new_id: String,
        old_id: String,
    }

    /// Servidor com o AxolotlClient (2 versões) que depende da Legacy Fabric API.
    async fn modrinth_server() -> Fixture {
        let sha = rixs_core::fsutil::sha1_bytes;
        let mut versions: serde_json::Value =
            serde_json::from_str(&fixture("versions-axolotl.json")).unwrap();
        let mut deps: serde_json::Value =
            serde_json::from_str(&fixture("versions-lfapi.json")).unwrap();
        let point = |v: &mut serde_json::Value, path: &str, bytes: &[u8]| {
            v["files"][0]["url"] = format!("{{{{BASE}}}}{path}").into();
            v["files"][0]["hashes"]["sha1"] = sha(bytes).into();
            v["files"][0]["size"] = bytes.len().into();
        };
        point(&mut versions[0], "/f/axo-new.jar", &jar_bytes(1));
        point(&mut versions[1], "/f/axo-old.jar", &jar_bytes(2));
        point(&mut deps[0], "/f/lfapi.jar", &jar_bytes(3));
        let new_id = versions[0]["id"].as_str().unwrap().to_owned();
        let old_id = versions[1]["id"].as_str().unwrap().to_owned();
        let projects = format!(
            "[{},{}]",
            fixture("project.json"),
            r#"{"id":"9CJED7xi","slug":"legacy-fabric-api","title":"Legacy Fabric API","description":"","project_type":"mod","downloads":1}"#
        );
        // Busca por hash: o arquivo antigo do AxolotlClient é reconhecido; o "update" aponta a versão nova.
        let by_hash = format!("{{\"{}\":{}}}", sha(&jar_bytes(2)), versions[1]);
        let update = format!("{{\"{}\":{}}}", sha(&jar_bytes(2)), versions[0]);
        let server = serve(vec![
            Route::get("/project/p2rxzX0q/version", 200, &versions.to_string()),
            Route::get("/project/9CJED7xi/version", 200, &deps.to_string()),
            Route::get(&format!("/version/{old_id}"), 200, &versions[1].to_string()),
            Route::get(&format!("/version/{new_id}"), 200, &versions[0].to_string()),
            Route::get("/projects", 200, &projects),
            Route::post("/version_files", 200, &by_hash),
            Route::post("/version_files/update", 200, &update),
            Route::file("/f/axo-new.jar", jar_bytes(1)),
            Route::file("/f/axo-old.jar", jar_bytes(2)),
            Route::file("/f/lfapi.jar", jar_bytes(3)),
        ])
        .await;
        Fixture {
            server,
            new_id,
            old_id,
        }
    }

    fn manager(dir: &Path, f: &Fixture) -> ContentManager {
        ContentManager::new(
            dir,
            Modrinth::with_base(&f.server.base),
            DownloadOptions::default(),
        )
    }

    #[tokio::test]
    async fn installs_with_required_dependency() {
        let f = modrinth_server().await;
        let dir = tempfile::tempdir().unwrap();
        let m = manager(dir.path(), &f);
        let plan = m
            .plan_install("p2rxzX0q", ProjectKind::Mod, None)
            .await
            .unwrap();
        let titles: Vec<&str> = plan.items.iter().map(|i| i.title.as_str()).collect();
        assert_eq!(
            titles,
            [
                "AxolotlClient - Customizable HUD & Client QoL Features",
                "Legacy Fabric API"
            ]
        );
        assert_eq!(plan.items[1].reason, PlanReason::Dependency);
        assert_eq!(plan.items[0].version.id, f.new_id);
        assert!(plan.conflicts.is_empty());
        let files = m.apply(&plan).await.unwrap();
        assert_eq!(
            files,
            [
                "AxolotlClient-3.0.6+1.8.9.jar",
                "legacy-fabric-api-1.13.5.jar"
            ]
        );
        assert_eq!(
            std::fs::read(dir.path().join("mods/legacy-fabric-api-1.13.5.jar")).unwrap(),
            jar_bytes(3)
        );
        let list = m.list(ProjectKind::Mod).unwrap();
        assert_eq!(list.len(), 2);
        assert!(list.iter().all(|e| e.project_id.is_some() && e.enabled));
        // A dependência já instalada não entra de novo no plano.
        let again = m
            .plan_install("p2rxzX0q", ProjectKind::Mod, None)
            .await
            .unwrap();
        assert_eq!(again.items.len(), 1);
    }

    #[tokio::test]
    async fn identifies_updates_and_reverts() {
        let f = modrinth_server().await;
        let dir = tempfile::tempdir().unwrap();
        let m = manager(dir.path(), &f);
        // Arquivo colocado à mão (versão antiga), com nome qualquer.
        std::fs::create_dir_all(dir.path().join("mods")).unwrap();
        std::fs::write(dir.path().join("mods/axolotl-antigo.jar"), jar_bytes(2)).unwrap();
        assert_eq!(m.identify_unknown(ProjectKind::Mod).await.unwrap(), 1);
        let entry = &m.list(ProjectKind::Mod).unwrap()[0];
        assert_eq!(entry.version_number.as_deref(), Some("3.0.5+1.8.9"));
        assert!(entry.title.starts_with("AxolotlClient"));

        let updates = m.check_updates(ProjectKind::Mod).await.unwrap();
        assert_eq!(updates.len(), 1);
        assert_eq!(updates[0].latest.id, f.new_id);
        let plan = m
            .plan_install("p2rxzX0q", ProjectKind::Mod, Some(&f.new_id))
            .await
            .unwrap();
        // A Legacy Fabric API (dependência) entraria junto; aqui testamos só a troca do mod.
        m.apply(&InstallPlan {
            items: plan.items.into_iter().take(1).collect(),
            ..plan
        })
        .await
        .unwrap();
        let list = m.list(ProjectKind::Mod).unwrap();
        assert_eq!(list.len(), 1, "o arquivo antigo é trocado pelo novo");
        assert_eq!(list[0].file_name, "AxolotlClient-3.0.6+1.8.9.jar");
        assert!(list[0].can_revert);

        m.revert(ProjectKind::Mod, "AxolotlClient-3.0.6+1.8.9.jar")
            .await
            .unwrap();
        let list = m.list(ProjectKind::Mod).unwrap();
        assert_eq!(list[0].version_number.as_deref(), Some("3.0.5+1.8.9"));
        assert!(!list[0].can_revert);
        assert_eq!(f.server.hits(&format!("/version/{}", f.old_id)), 1);
    }

    #[test]
    fn resource_pack_order_roundtrip() {
        let dir = tempfile::tempdir().unwrap();
        std::fs::write(
            dir.path().join("options.txt"),
            "fov:0.0\nresourcePacks:[\"b.zip\",\"a.zip\"]\nlang:pt_BR\n",
        )
        .unwrap();
        let m = ContentManager::new(dir.path(), Modrinth::default(), DownloadOptions::default());
        assert_eq!(m.resource_pack_order(), ["a.zip", "b.zip"]);
        m.set_resource_pack_order(&["c.zip".into(), "a.zip".into()])
            .unwrap();
        let text = std::fs::read_to_string(dir.path().join("options.txt")).unwrap();
        assert!(text.contains("resourcePacks:[\"a.zip\",\"c.zip\"]"));
        assert!(text.contains("fov:0.0") && text.contains("lang:pt_BR"));
    }

    fn make_pack(path: &Path, description: &str) {
        let mut z = zip::ZipWriter::new(std::fs::File::create(path).unwrap());
        z.start_file("pack.mcmeta", zip::write::SimpleFileOptions::default())
            .unwrap();
        z.write_all(
            format!(r#"{{"pack":{{"pack_format":1,"description":"{description}"}}}}"#).as_bytes(),
        )
        .unwrap();
        z.start_file("pack.png", zip::write::SimpleFileOptions::default())
            .unwrap();
        z.write_all(&[0x89, b'P', b'N', b'G']).unwrap();
        z.finish().unwrap();
    }

    #[test]
    fn local_files_toggle_and_remove() {
        let dir = tempfile::tempdir().unwrap();
        let src = tempfile::tempdir().unwrap();
        let m = ContentManager::new(dir.path(), Modrinth::default(), DownloadOptions::default());
        std::fs::write(src.path().join("meu-mod.jar"), b"jar").unwrap();
        make_pack(&src.path().join("Pack PvP.zip"), "Pack de PvP");
        std::fs::write(src.path().join("foto.png"), b"x").unwrap();
        assert_eq!(
            m.add_local_file(&src.path().join("meu-mod.jar")).unwrap(),
            ProjectKind::Mod
        );
        assert_eq!(
            m.add_local_file(&src.path().join("Pack PvP.zip")).unwrap(),
            ProjectKind::ResourcePack
        );
        assert!(m.add_local_file(&src.path().join("foto.png")).is_err());

        let mods = m.list(ProjectKind::Mod).unwrap();
        assert_eq!(mods.len(), 1);
        assert!(mods[0].enabled);
        m.set_mod_enabled("meu-mod.jar", false).unwrap();
        assert!(dir.path().join("mods/meu-mod.jar.disabled").exists());
        assert!(!m.list(ProjectKind::Mod).unwrap()[0].enabled);
        m.set_mod_enabled("meu-mod.jar", true).unwrap();
        assert!(dir.path().join("mods/meu-mod.jar").exists());
        assert!(m.set_mod_enabled("../fora.jar", true).is_err());

        let packs = m.list(ProjectKind::ResourcePack).unwrap();
        assert_eq!(packs[0].description.as_deref(), Some("Pack de PvP"));
        assert!(
            packs[0]
                .pack_icon
                .as_deref()
                .unwrap()
                .starts_with("data:image/png;base64,")
        );
        assert!(!packs[0].enabled);
        m.set_resource_pack_order(&["Pack PvP.zip".into()]).unwrap();
        assert!(m.list(ProjectKind::ResourcePack).unwrap()[0].enabled);
        m.remove(ProjectKind::ResourcePack, "Pack PvP.zip").unwrap();
        assert!(m.list(ProjectKind::ResourcePack).unwrap().is_empty());
        assert!(m.resource_pack_order().is_empty());
        m.remove(ProjectKind::Mod, "meu-mod.jar").unwrap();
        assert!(m.list(ProjectKind::Mod).unwrap().is_empty());
    }
}
