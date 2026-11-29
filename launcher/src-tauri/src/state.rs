//! Estado compartilhado entre os comandos.

use rixs_auth::accounts::AccountManager;
use rixs_auth::config::MsaConfig;
use rixs_auth::i18n::Locale;
use rixs_auth::oauth::DeviceCode;
use rixs_auth::vault::KeyringVault;
use rixs_core::paths::DataDirs;
use rixs_core::profiles::ProfileStore;
use rixs_core::settings::LauncherSettings;
use std::sync::Arc;
use std::sync::atomic::AtomicBool;
use tokio::sync::Mutex;

/// Em que ponto está o botão JOGAR.
#[derive(Debug, Clone, Copy, PartialEq, Eq, serde::Serialize)]
#[serde(rename_all = "camelCase")]
pub enum PlayPhase {
    Idle,
    Downloading,
    Verifying,
    Launching,
    Playing,
}

pub struct AppState {
    pub dirs: DataDirs,
    pub accounts: AccountManager<KeyringVault>,
    pub profiles: ProfileStore,
    pub device_code: Mutex<Option<DeviceCode>>,
    pub play_phase: Arc<std::sync::Mutex<PlayPhase>>,
    pub cancel: Arc<AtomicBool>,
}

impl AppState {
    #[must_use]
    pub fn new(dirs: DataDirs) -> Self {
        Self {
            accounts: AccountManager::new(
                dirs.accounts_json(),
                KeyringVault,
                MsaConfig::from_env(),
            ),
            profiles: ProfileStore::new(dirs.instances()),
            dirs,
            device_code: Mutex::new(None),
            play_phase: Arc::new(std::sync::Mutex::new(PlayPhase::Idle)),
            cancel: Arc::default(),
        }
    }

    pub fn settings(&self) -> LauncherSettings {
        LauncherSettings::load(&self.dirs.launcher_json()).unwrap_or_default()
    }

    pub fn locale(&self) -> Locale {
        Locale::detect(self.settings().locale.as_deref())
    }
}
