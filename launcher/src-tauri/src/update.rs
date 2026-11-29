//! Atualização do launcher (plugin updater do Tauri). A chave pública vem do build
//! (`TAURI_UPDATER_PUBKEY`); sem ela, a atualização automática fica desligada.

use serde::Serialize;
use tauri::AppHandle;
use tauri_plugin_updater::UpdaterExt as _;

/// Chave pública do updater embutida no build oficial.
fn pubkey() -> Option<&'static str> {
    option_env!("TAURI_UPDATER_PUBKEY").filter(|k| !k.trim().is_empty())
}

/// Resultado da verificação.
#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct UpdateInfo {
    /// Atualização automática disponível neste build?
    enabled: bool,
    /// Versão nova, se houver.
    version: Option<String>,
    notes: Option<String>,
}

fn updater(app: &AppHandle) -> Result<Option<tauri_plugin_updater::Updater>, String> {
    let Some(key) = pubkey() else {
        return Ok(None);
    };
    app.updater_builder()
        .pubkey(key)
        .build()
        .map(Some)
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub async fn check_update(app: AppHandle) -> Result<UpdateInfo, String> {
    let Some(updater) = updater(&app)? else {
        return Ok(UpdateInfo {
            enabled: false,
            version: None,
            notes: None,
        });
    };
    let update = updater.check().await.map_err(|e| e.to_string())?;
    Ok(UpdateInfo {
        enabled: true,
        version: update.as_ref().map(|u| u.version.clone()),
        notes: update.and_then(|u| u.body),
    })
}

/// Baixa, confere a assinatura, instala e reinicia o launcher.
#[tauri::command]
pub async fn install_update(app: AppHandle) -> Result<(), String> {
    let Some(updater) = updater(&app)? else {
        return Err("atualização automática desligada neste build".into());
    };
    let Some(update) = updater.check().await.map_err(|e| e.to_string())? else {
        return Ok(());
    };
    update
        .download_and_install(|_, _| {}, || {})
        .await
        .map_err(|e| e.to_string())?;
    app.restart();
}
