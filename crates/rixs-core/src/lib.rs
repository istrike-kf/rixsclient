//! Núcleo do Rixs Launcher.
//!
//! Este crate não conhece interface gráfica: tudo aqui roda pela CLI (`rixs-cli`)
//! e o launcher (Tauri) só chama estas funções.

pub mod assets;
pub mod brand;
pub mod crash;
pub mod download;
pub mod fsutil;
pub mod http;
pub mod import;
pub mod install;
pub mod java;
pub mod jvm;
pub mod launch;
pub mod library;
pub mod manifest;
pub mod maven;
pub mod memory;
pub mod natives;
pub mod options;
pub mod paths;
pub mod platform;
pub mod process;
pub mod profiles;
pub mod release;
pub mod rules;
pub mod settings;
pub mod skins;
pub mod version;

/// Versão do núcleo, vinda do `Cargo.toml`.
pub const VERSION: &str = env!("CARGO_PKG_VERSION");

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn version_is_semver() {
        let parts: Vec<&str> = VERSION.split('.').collect();
        assert_eq!(parts.len(), 3, "versão deve ter 3 partes: {VERSION}");
        assert!(parts.iter().all(|p| p.parse::<u32>().is_ok()));
    }
}
