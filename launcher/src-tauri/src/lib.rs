//! Casca Tauri do Rixs Launcher. A lógica fica no `rixs-core` e no `rixs-auth`;
//! aqui só expomos comandos finos para a interface.

mod commands;
mod play;
mod state;

use state::AppState;

/// Inicia o aplicativo.
///
/// # Panics
/// Se o Tauri não conseguir criar a janela (por exemplo, sem WebView no sistema).
pub fn run() {
    tauri::Builder::default()
        .manage(AppState::new(rixs_core::paths::DataDirs::default_location()))
        .invoke_handler(tauri::generate_handler![
            commands::core_info,
            commands::system_info,
            commands::get_settings,
            commands::save_settings,
            commands::list_accounts,
            commands::add_offline_account,
            commands::select_account,
            commands::remove_account,
            commands::login_microsoft_browser,
            commands::device_code_start,
            commands::device_code_finish,
            commands::list_profiles,
            commands::create_profile,
            commands::update_profile,
            commands::duplicate_profile,
            commands::delete_profile,
            play::play,
            play::cancel_play,
            play::play_status,
        ])
        .run(tauri::generate_context!())
        .expect("falha ao iniciar o Rixs Launcher");
}
