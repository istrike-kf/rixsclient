//! Comandos de conteúdo: Explorar (Modrinth), mods e resource packs do perfil, modpacks,
//! OptiFine e arquivos arrastados para a janela.

use crate::state::AppState;
use rixs_core::download::DownloadOptions;
use rixs_core::profiles::Profile;
use rixs_mods::content::{ContentEntry, ContentManager, InstallPlan, UpdateInfo};
use rixs_mods::modrinth::{Modrinth, Project, ProjectKind, SearchQuery, SearchResults, Version};
use rixs_mods::optifine::{self, OptiFineJar};
use serde::Serialize;
use std::path::PathBuf;
use tauri::State;

type CmdResult<T> = Result<T, String>;

fn err(e: impl std::fmt::Display) -> String {
    e.to_string()
}

fn manager(state: &AppState, profile_id: &str) -> CmdResult<ContentManager> {
    state.profiles.get(profile_id).map_err(err)?;
    Ok(ContentManager::new(
        state.profiles.game_dir(profile_id),
        Modrinth::default(),
        DownloadOptions {
            concurrency: state.settings().concurrent_downloads,
            ..DownloadOptions::default()
        },
    ))
}

#[tauri::command]
pub async fn modrinth_search(query: SearchQuery) -> CmdResult<SearchResults> {
    Modrinth::default().search(&query).await.map_err(err)
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ProjectDetails {
    project: Project,
    versions: Vec<Version>,
}

#[tauri::command]
pub async fn modrinth_project(id: String, kind: ProjectKind) -> CmdResult<ProjectDetails> {
    let m = Modrinth::default();
    let (project, versions) = tokio::join!(m.project(&id), m.versions(&id, kind));
    Ok(ProjectDetails {
        project: project.map_err(err)?,
        versions: versions.map_err(err)?,
    })
}

#[tauri::command]
pub async fn content_list(
    state: State<'_, AppState>,
    profile_id: String,
    kind: ProjectKind,
) -> CmdResult<Vec<ContentEntry>> {
    let m = manager(&state, &profile_id)?;
    // Identificar arquivos soltos é um bônus: sem internet, a lista sai do mesmo jeito.
    if let Err(e) = m.identify_unknown(kind).await {
        tracing::debug!("não foi possível identificar arquivos: {e}");
    }
    m.list(kind).map_err(err)
}

#[tauri::command]
pub async fn content_plan(
    state: State<'_, AppState>,
    profile_id: String,
    project_id: String,
    kind: ProjectKind,
    version_id: Option<String>,
) -> CmdResult<InstallPlan> {
    manager(&state, &profile_id)?
        .plan_install(&project_id, kind, version_id.as_deref())
        .await
        .map_err(err)
}

#[tauri::command]
pub async fn content_apply(
    state: State<'_, AppState>,
    profile_id: String,
    plan: InstallPlan,
) -> CmdResult<Vec<String>> {
    let profile = state.profiles.get(&profile_id).map_err(err)?;
    if plan.kind == ProjectKind::Mod && profile.effective_loader() != "legacy-fabric" {
        return Err("Este perfil não usa o Legacy Fabric. Mods só funcionam em perfis com Legacy Fabric (por exemplo, o Rixs Client).".into());
    }
    manager(&state, &profile_id)?
        .apply(&plan)
        .await
        .map_err(err)
}

#[tauri::command]
pub fn content_set_enabled(
    state: State<'_, AppState>,
    profile_id: String,
    file_name: String,
    enabled: bool,
) -> CmdResult<()> {
    manager(&state, &profile_id)?
        .set_mod_enabled(&file_name, enabled)
        .map_err(err)
}

#[tauri::command]
pub fn content_remove(
    state: State<'_, AppState>,
    profile_id: String,
    kind: ProjectKind,
    file_name: String,
) -> CmdResult<()> {
    manager(&state, &profile_id)?
        .remove(kind, &file_name)
        .map_err(err)
}

#[tauri::command]
pub async fn content_updates(
    state: State<'_, AppState>,
    profile_id: String,
    kind: ProjectKind,
) -> CmdResult<Vec<UpdateInfo>> {
    manager(&state, &profile_id)?
        .check_updates(kind)
        .await
        .map_err(err)
}

#[tauri::command]
pub async fn content_revert(
    state: State<'_, AppState>,
    profile_id: String,
    kind: ProjectKind,
    file_name: String,
) -> CmdResult<()> {
    manager(&state, &profile_id)?
        .revert(kind, &file_name)
        .await
        .map_err(err)
}

#[tauri::command]
pub fn resourcepacks_set_order(
    state: State<'_, AppState>,
    profile_id: String,
    order: Vec<String>,
) -> CmdResult<()> {
    manager(&state, &profile_id)?
        .set_resource_pack_order(&order)
        .map_err(err)
}

/// Resultado de um arquivo arrastado para a janela.
#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DropResult {
    file: String,
    ok: bool,
    message: String,
    /// Perfil criado (para `.mrpack`).
    profile: Option<Profile>,
}

#[tauri::command]
pub async fn add_dropped_files(
    state: State<'_, AppState>,
    profile_id: String,
    paths: Vec<PathBuf>,
) -> CmdResult<Vec<DropResult>> {
    let m = manager(&state, &profile_id)?;
    let mut out = Vec::new();
    for path in paths {
        let file = path
            .file_name()
            .map(|n| n.to_string_lossy().into_owned())
            .unwrap_or_default();
        if file.ends_with(".mrpack") {
            match import_mrpack(&state, &path).await {
                Ok(p) => out.push(DropResult {
                    file,
                    ok: true,
                    message: p.name.clone(),
                    profile: Some(p),
                }),
                Err(e) => out.push(DropResult {
                    file,
                    ok: false,
                    message: e,
                    profile: None,
                }),
            }
            continue;
        }
        match m.add_local_file(&path) {
            Ok(kind) => out.push(DropResult {
                file,
                ok: true,
                message: kind.api_name().into(),
                profile: None,
            }),
            Err(e) => out.push(DropResult {
                file,
                ok: false,
                message: e.to_string(),
                profile: None,
            }),
        }
    }
    Ok(out)
}

async fn import_mrpack(state: &AppState, path: &std::path::Path) -> CmdResult<Profile> {
    let ram = rixs_core::memory::system_info().recommended_ram_mb;
    rixs_mods::mrpack::import(
        path,
        &state.profiles,
        Profile {
            ram_max_mb: ram,
            icon: "pickaxe".into(),
            ..Profile::default()
        },
        &rixs_core::http::client(),
        &DownloadOptions::default(),
    )
    .await
    .map_err(err)
}

/// Instala um modpack do Modrinth: baixa o `.mrpack` da versão mais nova e cria um perfil.
#[tauri::command]
pub async fn modpack_install(state: State<'_, AppState>, project_id: String) -> CmdResult<Profile> {
    let m = Modrinth::default();
    let version = m
        .versions(&project_id, ProjectKind::Modpack)
        .await
        .map_err(err)?
        .into_iter()
        .next()
        .ok_or("Este modpack não tem versão para a 1.8.9.")?;
    let file = version
        .primary_file()
        .ok_or("O modpack não tem arquivo para baixar.")?;
    let dest = state
        .dirs
        .cache()
        .join("modpacks")
        .join(format!("{}.mrpack", version.id));
    rixs_core::download::download_all(
        &m.http,
        vec![rixs_core::download::DownloadTask {
            url: file.url.clone(),
            dest: dest.clone(),
            sha1: Some(file.hashes.sha1.clone()),
            size: Some(file.size),
        }],
        &DownloadOptions::default(),
    )
    .await
    .map_err(err)?;
    import_mrpack(&state, &dest).await
}

/// Traz servidores, opções e resource packs da pasta `.minecraft` para o perfil.
#[tauri::command]
pub fn import_minecraft(
    state: State<'_, AppState>,
    profile_id: String,
) -> CmdResult<rixs_core::import::ImportSummary> {
    let source = rixs_core::import::default_minecraft_dir()
        .filter(|d| d.is_dir())
        .ok_or("Não achei a pasta .minecraft neste computador.")?;
    let game_dir = state.profiles.game_dir(&profile_id);
    rixs_core::import::import(&source, &game_dir).map_err(err)
}

#[tauri::command]
pub fn optifine_find() -> Vec<OptiFineJar> {
    optifine::find_in(&optifine::download_dirs())
}

/// Instala o OptiFine encontrado num perfil (no perfil Rixs, junto com o Rixs Client).
#[tauri::command]
pub async fn optifine_install(
    state: State<'_, AppState>,
    profile_id: String,
    jar: OptiFineJar,
) -> CmdResult<Profile> {
    // Só aceita arquivos que o próprio launcher encontrou na pasta Downloads.
    if !optifine::find_in(&optifine::download_dirs()).contains(&jar) {
        return Err("Arquivo do OptiFine não encontrado na pasta Downloads.".into());
    }
    let mut profile = state.profiles.get(&profile_id).map_err(err)?;
    // Garante a 1.8.9 e o Java 8 antes de preparar o OptiFine.
    let installer =
        rixs_core::install::Installer::new(state.dirs.clone(), DownloadOptions::default());
    let base = installer.install("1.8.9", |_| {}).await.map_err(err)?;
    optifine::install(&jar, &state.dirs, &base.java)
        .await
        .map_err(err)?;
    // No perfil Rixs, o OptiFine roda junto com o mod; nos outros, o perfil vira vanilla + OptiFine.
    if profile.kind != rixs_core::profiles::ProfileKind::Rixs {
        profile.loader = "optifine".into();
    }
    profile.loader_version = Some(jar.version);
    state.profiles.save(&profile).map_err(err)?;
    Ok(profile)
}

/// Abre um link no navegador. Só endereços conhecidos (OptiFine, Minecraft, Modrinth).
#[tauri::command]
pub fn open_url(url: String) -> CmdResult<()> {
    let parsed = url::Url::parse(&url).map_err(err)?;
    let allowed = parsed.scheme() == "https"
        && matches!(
            parsed.host_str(),
            Some(
                "optifine.net"
                    | "www.minecraft.net"
                    | "modrinth.com"
                    | "github.com"
                    | "account.xbox.com"
                    | "account.microsoft.com"
            )
        );
    if !allowed {
        return Err("Endereço não permitido.".into());
    }
    crate::commands::open_in_browser(&url);
    Ok(())
}
