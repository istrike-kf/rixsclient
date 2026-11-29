//! Comandos chamados pela interface (`invoke`). Erros voltam como texto já traduzido.

use crate::state::AppState;
use rixs_auth::accounts::{Account, AccountsFile};
use rixs_core::brand;
use rixs_core::memory::SystemInfo;
use rixs_core::profiles::Profile;
use rixs_core::settings::LauncherSettings;
use serde::Serialize;
use tauri::State;

type CmdResult<T> = Result<T, String>;

/// Informações básicas do núcleo, mostradas em Sobre.
#[derive(Debug, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct CoreInfo {
    product: &'static str,
    launcher: &'static str,
    core_version: &'static str,
    os: &'static str,
    arch: &'static str,
    data_dir: String,
}

#[tauri::command]
pub fn core_info(state: State<'_, AppState>) -> CoreInfo {
    CoreInfo {
        product: brand::PRODUCT_NAME,
        launcher: brand::LAUNCHER_NAME,
        core_version: rixs_core::VERSION,
        os: std::env::consts::OS,
        arch: std::env::consts::ARCH,
        data_dir: state.dirs.root().display().to_string(),
    }
}

#[tauri::command]
pub fn system_info() -> SystemInfo {
    rixs_core::memory::system_info()
}

#[tauri::command]
pub fn get_settings(state: State<'_, AppState>) -> LauncherSettings {
    state.settings()
}

#[tauri::command]
pub fn save_settings(
    state: State<'_, AppState>,
    settings: LauncherSettings,
) -> CmdResult<LauncherSettings> {
    settings
        .save(&state.dirs.launcher_json())
        .map_err(|e| e.to_string())?;
    Ok(state.settings())
}

#[tauri::command]
pub fn list_accounts(state: State<'_, AppState>) -> CmdResult<AccountsFile> {
    state.accounts.load().map_err(|e| e.message(state.locale()))
}

#[tauri::command]
pub fn add_offline_account(state: State<'_, AppState>, nick: String) -> CmdResult<Account> {
    state
        .accounts
        .add_offline(&nick)
        .map_err(|e| e.message(state.locale()))
}

#[tauri::command]
pub fn select_account(state: State<'_, AppState>, id: String) -> CmdResult<Account> {
    state
        .accounts
        .select(&id)
        .map_err(|e| e.message(state.locale()))
}

#[tauri::command]
pub fn remove_account(state: State<'_, AppState>, id: String) -> CmdResult<Account> {
    state
        .accounts
        .remove(&id)
        .map_err(|e| e.message(state.locale()))
}

pub fn open_in_browser(url: &str) {
    let result = if cfg!(target_os = "windows") {
        std::process::Command::new("cmd")
            .args(["/C", "start", "", url])
            .spawn()
    } else if cfg!(target_os = "macos") {
        std::process::Command::new("open").arg(url).spawn()
    } else {
        std::process::Command::new("xdg-open").arg(url).spawn()
    };
    if let Err(e) = result {
        tracing::warn!("não foi possível abrir o navegador: {e}");
    }
}

#[tauri::command]
pub async fn login_microsoft_browser(state: State<'_, AppState>) -> CmdResult<Account> {
    let locale = state.locale();
    let tokens = state
        .accounts
        .oauth()
        .login_with_browser(locale, open_in_browser)
        .await
        .map_err(|e| e.message(locale))?;
    state
        .accounts
        .add_microsoft(tokens)
        .await
        .map_err(|e| e.message(locale))
}

/// Código para o login em outro aparelho.
#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DeviceCodeInfo {
    user_code: String,
    verification_uri: String,
    expires_in: u64,
}

#[tauri::command]
pub async fn device_code_start(state: State<'_, AppState>) -> CmdResult<DeviceCodeInfo> {
    let locale = state.locale();
    let code = state
        .accounts
        .oauth()
        .start_device_code()
        .await
        .map_err(|e| e.message(locale))?;
    let info = DeviceCodeInfo {
        user_code: code.user_code.clone(),
        verification_uri: code.verification_uri.clone(),
        expires_in: code.expires_in,
    };
    *state.device_code.lock().await = Some(code);
    Ok(info)
}

#[tauri::command]
pub async fn device_code_finish(state: State<'_, AppState>) -> CmdResult<Account> {
    let locale = state.locale();
    let code = state
        .device_code
        .lock()
        .await
        .take()
        .ok_or_else(|| rixs_auth::AuthError::DeviceCodeExpired.message(locale))?;
    let tokens = state
        .accounts
        .oauth()
        .poll_device_code(&code)
        .await
        .map_err(|e| e.message(locale))?;
    state
        .accounts
        .add_microsoft(tokens)
        .await
        .map_err(|e| e.message(locale))
}

#[tauri::command]
pub fn list_profiles(state: State<'_, AppState>) -> CmdResult<Vec<Profile>> {
    let ram = rixs_core::memory::system_info().recommended_ram_mb;
    state
        .profiles
        .ensure_default(ram)
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub fn create_profile(state: State<'_, AppState>, profile: Profile) -> CmdResult<Profile> {
    state.profiles.create(profile).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn update_profile(state: State<'_, AppState>, profile: Profile) -> CmdResult<Profile> {
    state.profiles.get(&profile.id).map_err(|e| e.to_string())?;
    state.profiles.save(&profile).map_err(|e| e.to_string())?;
    Ok(profile)
}

#[tauri::command]
pub fn duplicate_profile(
    state: State<'_, AppState>,
    id: String,
    name: String,
) -> CmdResult<Profile> {
    state
        .profiles
        .duplicate(&id, &name)
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub fn delete_profile(state: State<'_, AppState>, id: String) -> CmdResult<()> {
    state.profiles.delete(&id).map_err(|e| e.to_string())
}

/// Uma skin da biblioteca local, com a imagem para a prévia.
#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct SkinEntry {
    file: String,
    data_url: String,
}

#[tauri::command]
pub fn list_skins(state: State<'_, AppState>) -> Vec<SkinEntry> {
    use base64::Engine;
    let dir = state.dirs.skins();
    rixs_core::skins::list(&dir)
        .into_iter()
        .filter_map(|file| {
            let bytes = std::fs::read(dir.join(&file)).ok()?;
            Some(SkinEntry {
                data_url: format!(
                    "data:image/png;base64,{}",
                    base64::engine::general_purpose::STANDARD.encode(bytes)
                ),
                file,
            })
        })
        .collect()
}

#[tauri::command]
pub fn import_skin(
    state: State<'_, AppState>,
    name: String,
    data_base64: String,
) -> CmdResult<String> {
    use base64::Engine;
    let bytes = base64::engine::general_purpose::STANDARD
        .decode(data_base64.trim())
        .map_err(|_| rixs_core::skins::SkinError::Invalid.to_string())?;
    rixs_core::skins::import(&state.dirs.skins(), &name, &bytes).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn delete_skin(state: State<'_, AppState>, file: String) -> CmdResult<()> {
    if let Some(p) = rixs_core::skins::path(&state.dirs.skins(), &file) {
        std::fs::remove_file(p).map_err(|e| e.to_string())?;
    }
    Ok(())
}
