//! Casca Tauri do Rixs Launcher. A lógica fica no `rixs-core` e no `rixs-auth`;
//! aqui só expomos comandos finos para a interface.

mod commands;
mod content;
mod play;
mod state;
mod update;

use state::AppState;

/// Inicia o aplicativo.
///
/// # Panics
/// Se o Tauri não conseguir criar a janela (por exemplo, sem WebView no sistema).
pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_updater::Builder::new().build())
        .manage(AppState::new(rixs_core::paths::DataDirs::default_location()))
        .invoke_handler(tauri::generate_handler![
            commands::core_info,
            update::check_update,
            update::install_update,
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
            commands::list_skins,
            commands::import_skin,
            commands::delete_skin,
            play::play,
            play::cancel_play,
            play::play_status,
            content::modrinth_search,
            content::modrinth_project,
            content::content_list,
            content::content_plan,
            content::content_apply,
            content::content_set_enabled,
            content::content_remove,
            content::content_updates,
            content::content_revert,
            content::resourcepacks_set_order,
            content::add_dropped_files,
            content::modpack_install,
            content::optifine_find,
            content::import_minecraft,
            content::optifine_install,
            content::open_url,
        ])
        .run(tauri::generate_context!())
        .expect("falha ao iniciar o Rixs Launcher");
}
