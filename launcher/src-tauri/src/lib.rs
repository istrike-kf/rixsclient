//! Casca Tauri do Rixs Launcher. A lógica fica no `rixs-core`; aqui só expomos comandos.

use rixs_core::brand;
use serde::Serialize;

/// Informações básicas do núcleo, mostradas na tela inicial.
#[derive(Debug, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct CoreInfo {
    product: &'static str,
    launcher: &'static str,
    core_version: &'static str,
    os: &'static str,
    arch: &'static str,
}

#[tauri::command]
fn core_info() -> CoreInfo {
    CoreInfo {
        product: brand::PRODUCT_NAME,
        launcher: brand::LAUNCHER_NAME,
        core_version: rixs_core::VERSION,
        os: std::env::consts::OS,
        arch: std::env::consts::ARCH,
    }
}

/// Inicia o aplicativo.
///
/// # Panics
/// Se o Tauri não conseguir criar a janela (por exemplo, sem WebView no sistema).
pub fn run() {
    tauri::Builder::default()
        .invoke_handler(tauri::generate_handler![core_info])
        .run(tauri::generate_context!())
        .expect("falha ao iniciar o Rixs Launcher");
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn core_info_serializes_camel_case() {
        let json = serde_json::to_value(core_info()).unwrap();
        assert_eq!(json["product"], "Rixs Client");
        assert_eq!(json["coreVersion"], rixs_core::VERSION);
    }
}
