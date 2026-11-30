//! Botão JOGAR: instala o que faltar (com progresso), abre o jogo e transmite os logs.
//!
//! Eventos enviados para a interface:
//! - `play-phase`: `idle`, `downloading`, `verifying`, `launching` ou `playing`
//! - `play-progress`: `{ doneFiles, totalFiles, bytes, totalBytes }`
//! - `game-log`: `{ level, text }` (sem tokens)
//! - `game-exit`: `{ code, crashed, crashReport, error }`

use crate::state::{AppState, PlayPhase};
use rixs_core::download::{DownloadOptions, Progress};
use rixs_core::install::{Installer, Stage};
use rixs_core::launch::{AuthInfo, LaunchSpec, QuickPlayServer, build_command};
use rixs_core::process::{LogLevel, run_game};
use serde::Serialize;
use std::sync::Arc;
use std::sync::atomic::Ordering;
use std::time::Duration;
use tauri::{AppHandle, Emitter, Manager, State};

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
struct ProgressEvent {
    done_files: usize,
    total_files: usize,
    bytes: u64,
    total_bytes: u64,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
struct LogEvent {
    level: &'static str,
    text: String,
}

#[derive(Debug, Clone, Serialize, Default)]
#[serde(rename_all = "camelCase")]
struct ExitEvent {
    code: Option<i32>,
    crashed: bool,
    crash_report: Option<String>,
    /// Causa reconhecida pelo analisador de crash (`memory`, `video`, `mixin`...).
    diagnosis: Option<String>,
    error: Option<String>,
}

fn level_name(level: LogLevel) -> &'static str {
    match level {
        LogLevel::Trace | LogLevel::Debug => "debug",
        LogLevel::Info => "info",
        LogLevel::Warn => "warn",
        LogLevel::Error | LogLevel::Fatal => "error",
        LogLevel::Unknown => "plain",
    }
}

fn set_phase(app: &AppHandle, phase: PlayPhase) {
    let state = app.state::<AppState>();
    if let Ok(mut p) = state.play_phase.lock() {
        *p = phase;
    }
    let _ = app.emit("play-phase", phase);
}

#[tauri::command]
pub fn play_status(state: State<'_, AppState>) -> PlayPhase {
    state.play_phase.lock().map_or(PlayPhase::Idle, |p| *p)
}

#[tauri::command]
pub fn cancel_play(state: State<'_, AppState>) {
    state.cancel.store(true, Ordering::Relaxed);
}

/// Começa a jogar com o perfil e a conta escolhidos. Responde na hora; o resto vem por eventos.
#[tauri::command]
pub fn play(
    app: AppHandle,
    state: State<'_, AppState>,
    profile_id: String,
    account_id: String,
) -> Result<(), String> {
    {
        let mut phase = state.play_phase.lock().map_err(|e| e.to_string())?;
        if *phase != PlayPhase::Idle {
            return Err("O jogo já está abrindo ou aberto.".into());
        }
        *phase = PlayPhase::Downloading;
    }
    state.cancel.store(false, Ordering::Relaxed);
    let app2 = app.clone();
    tauri::async_runtime::spawn(async move {
        let result = run(&app2, &profile_id, &account_id).await;
        let event = match result {
            Ok(e) => e,
            Err(error) => ExitEvent {
                error: Some(error),
                ..ExitEvent::default()
            },
        };
        let _ = app2.emit("game-exit", event);
        set_phase(&app2, PlayPhase::Idle);
    });
    Ok(())
}

async fn run(app: &AppHandle, profile_id: &str, account_id: &str) -> Result<ExitEvent, String> {
    let state = app.state::<AppState>();
    let locale = state.locale();
    let profile = state.profiles.get(profile_id).map_err(|e| e.to_string())?;
    let session = state
        .accounts
        .session(account_id)
        .await
        .map_err(|e| e.message(locale))?;
    let mut settings = state.settings();
    settings.last_profile = Some(profile.id.clone());
    let _ = settings.save(&state.dirs.launcher_json());

    set_phase(app, PlayPhase::Downloading);
    let progress: Arc<Progress> = Arc::default();
    let options = DownloadOptions {
        concurrency: settings.concurrent_downloads,
        progress: progress.clone(),
        cancel: state.cancel.clone(),
        ..DownloadOptions::default()
    };
    let ticker = {
        let app = app.clone();
        let progress = progress.clone();
        tauri::async_runtime::spawn(async move {
            loop {
                tokio::time::sleep(Duration::from_millis(250)).await;
                let (done_files, total_files, bytes, total_bytes) = progress.snapshot();
                let _ = app.emit(
                    "play-progress",
                    ProgressEvent {
                        done_files,
                        total_files,
                        bytes,
                        total_bytes,
                    },
                );
            }
        })
    };
    let version_id = match profile.effective_loader() {
        "rixs" => {
            let optifine = profile.loader_version.clone().ok_or(
                "O OptiFine é obrigatório no perfil Rixs. Abra o perfil e instale o OptiFine.",
            )?;
            let bundled = app
                .path()
                .resource_dir()
                .ok()
                .map(|d| d.join("resources").join("rixsclient-1.8.9.jar"));
            let mod_jar = rixs_mod_jar(&state.dirs, bundled)
                .await
                .ok_or("O mod do Rixs Client não foi encontrado. Reinstale o launcher.")?;
            rixs_mods::rixs_client::ensure_installed(&state.dirs, &mod_jar, Some(&optifine))
                .map_err(|e| e.to_string())?
        }
        "legacy-fabric" => rixs_mods::legacy_fabric::ensure_installed(
            &rixs_core::http::client(),
            &state.dirs,
            rixs_mods::legacy_fabric::META_URL,
            profile.loader_version.as_deref(),
        )
        .await
        .map_err(|e| e.to_string())?,
        "optifine" => {
            let v = profile
                .loader_version
                .clone()
                .ok_or("Instale o OptiFine pelo editor do perfil antes de jogar.")?;
            let id = rixs_mods::optifine::version_id(&v);
            if !state.dirs.version_json(&id).is_file() {
                return Err(
                    "O OptiFine deste perfil não está instalado. Abra o perfil e instale de novo."
                        .into(),
                );
            }
            id
        }
        _ => profile.minecraft_version.clone(),
    };
    let installer = Installer::new(state.dirs.clone(), options);
    let app_stage = app.clone();
    let installed = installer
        .install(&version_id, |stage| {
            if stage == Stage::Finishing {
                set_phase(&app_stage, PlayPhase::Verifying);
            }
        })
        .await;
    ticker.abort();
    let installed = installed.map_err(|e| e.to_string())?;

    set_phase(app, PlayPhase::Launching);
    let game_dir = state.profiles.game_dir(&profile.id);
    if profile.kind == rixs_core::profiles::ProfileKind::Rixs {
        // O mod agora vai pelo LaunchWrapper; um jar antigo do Fabric na pasta mods sobraria.
        let _ = std::fs::remove_file(game_dir.join("mods").join("rixsclient.jar"));
    }
    write_wardrobe(&state, &settings, &game_dir, session.user_type == "legacy")
        .map_err(|e| e.to_string())?;
    if profile.potato_mode {
        rixs_core::options::apply(&game_dir, rixs_core::options::POTATO)
            .map_err(|e| e.to_string())?;
    }
    let run_id = format!("{}-{}", profile.id, std::process::id());
    let natives_dir = state.dirs.natives(&run_id);
    let assets_root = state.dirs.assets();
    let game_assets = match (&installed.asset_index, &installed.version.asset_index) {
        (Some(index), Some(r)) => index
            .materialize(&r.id, &assets_root, &game_dir)
            .map_err(|e| e.to_string())?,
        _ => assets_root.clone(),
    };
    rixs_core::natives::extract_natives(
        &installed.libraries,
        &state.dirs.libraries(),
        &natives_dir,
    )
    .map_err(|e| e.to_string())?;
    let java_major = installed
        .version
        .java_version
        .as_ref()
        .map_or(8, |j| j.major_version);
    let mut jvm = profile.jvm_preset.args(java_major);
    jvm.extend(profile.extra_jvm_args.iter().cloned());
    let spec = LaunchSpec {
        version: &installed.version,
        libraries: &installed.libraries,
        platform: rixs_core::platform::Platform::current(),
        java: installed.java.clone(),
        game_dir: game_dir.clone(),
        libraries_dir: state.dirs.libraries(),
        client_jar: installed.client_jar.clone(),
        assets_root,
        game_assets,
        natives_dir: natives_dir.clone(),
        logging_config: installed.logging_config.clone(),
        auth: AuthInfo {
            player_name: session.name.clone(),
            uuid: session.uuid.clone(),
            access_token: session.access_token.clone(),
            user_type: session.user_type.clone(),
            xuid: None,
            client_id: None,
        },
        min_memory_mb: profile.ram_min_mb,
        max_memory_mb: profile.ram_max_mb,
        extra_jvm_args: jvm,
        extra_game_args: profile.extra_game_args.clone(),
        resolution: profile.resolution,
        fullscreen: profile.fullscreen,
        quick_play: profile
            .quick_play
            .as_deref()
            .and_then(QuickPlayServer::parse),
        launcher_version: rixs_core::VERSION.into(),
    };
    let mut command = build_command(&spec);
    // IPC com o client dentro do jogo (estado "jogando em ...").
    if let Ok(mut ipc) = rixs_ipc::start(rixs_core::VERSION, locale.tag()).await {
        command
            .env
            .push((rixs_ipc::ENV_IPC_PATH.into(), ipc.path.clone()));
        command
            .env
            .push((rixs_ipc::ENV_IPC_SECRET.into(), ipc.secret.clone()));
        command.secrets.push(ipc.secret.clone());
        let status_app = app.clone();
        tauri::async_runtime::spawn(async move {
            while let Some(status) = ipc.statuses.recv().await {
                let _ = status_app.emit("game-status", status);
            }
        });
    }
    let _ = app.emit(
        "game-log",
        LogEvent {
            level: "info",
            text: format!("Rixs Launcher: {command}"),
        },
    );
    let _ = state.profiles.touch(&profile.id);

    set_phase(app, PlayPhase::Playing);
    let window = app.get_webview_window("main");
    match (settings.on_launch.as_str(), &window) {
        ("minimize", Some(w)) => {
            let _ = w.minimize();
        }
        // "Fechar": a janela some enquanto o jogo roda e o launcher sai quando o jogo fechar.
        ("close", Some(w)) => {
            let _ = w.hide();
        }
        _ => {}
    }
    let log_app = app.clone();
    let exit = run_game(&command, &natives_dir, move |line| {
        let _ = log_app.emit(
            "game-log",
            LogEvent {
                level: level_name(line.level),
                text: line.text,
            },
        );
    })
    .await
    .map_err(|e| format!("Não foi possível abrir o Java: {e}"))?;
    if settings.on_launch == "close" {
        app.exit(exit.code.unwrap_or(0));
    } else if let Some(w) = window {
        let _ = w.unminimize();
    }
    let diagnosis = if exit.crashed() {
        rixs_core::crash::analyze(&game_dir, exit.crash_report.as_deref()).map(str::to_owned)
    } else {
        None
    };
    Ok(ExitEvent {
        code: exit.code,
        crashed: exit.crashed(),
        crash_report: exit.crash_report.map(|p| p.display().to_string()),
        diagnosis,
        error: None,
    })
}

/// Coloca o mod do Rixs Client (de `rixsclient/builds/`) na pasta `mods` do perfil.
async fn rixs_mod_jar(
    dirs: &rixs_core::paths::DataDirs,
    bundled: Option<std::path::PathBuf>,
) -> Option<std::path::PathBuf> {
    let local = dirs.rixs_builds().join("rixsclient-1.8.9.jar");
    // Build local (desenvolvimento) tem prioridade.
    if local.is_file() {
        return Some(local);
    }
    if let Some(key) = rixs_core::release::public_key() {
        let downloaded = dirs
            .rixs_builds()
            .join("release")
            .join("rixsclient-1.8.9.jar");
        match rixs_core::release::ensure_mod(
            &rixs_core::http::client(),
            rixs_core::release::LATEST_URL,
            key,
            "1.8.9",
            &downloaded,
        )
        .await
        {
            Ok(version) => tracing::info!("mod do Rixs Client {version} verificado"),
            // Sem internet: segue com a cópia já verificada antes, se houver.
            Err(e) => tracing::warn!("não foi possível atualizar o mod: {e}"),
        }
        if downloaded.is_file() {
            return Some(downloaded);
        }
    }
    // O mod que veio no instalador.
    bundled.filter(|b| b.is_file())
}

/// Grava as escolhas do Armário para o mod ler (`config/rixsclient/launcher.json`).
fn write_wardrobe(
    state: &AppState,
    settings: &rixs_core::settings::LauncherSettings,
    game_dir: &std::path::Path,
    offline: bool,
) -> std::io::Result<()> {
    let skin = if offline {
        settings
            .skin
            .as_deref()
            .and_then(|s| rixs_core::skins::path(&state.dirs.skins(), s))
            .map(|p| p.display().to_string())
    } else {
        None
    };
    let json = serde_json::json!({
        "cape": settings.cape,
        "hat": settings.hat,
        "wings": settings.wings,
        "skinPath": skin,
        "skinModel": settings.skin_model,
    });
    rixs_core::fsutil::write_atomic(
        &game_dir
            .join("config")
            .join("rixsclient")
            .join("launcher.json"),
        json.to_string().as_bytes(),
    )
}
