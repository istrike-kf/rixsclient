//! `launcher.json`: configurações do launcher (sem segredos), com `schemaVersion` e migrações.

use crate::fsutil::write_atomic;
use serde::{Deserialize, Serialize};
use std::path::Path;

/// Versão atual do formato de `launcher.json`.
pub const SCHEMA_VERSION: u32 = 1;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct LauncherSettings {
    pub schema_version: u32,
    /// `pt-BR`, `en-US` ou `es-ES`. `None` = seguir o sistema.
    pub locale: Option<String>,
    /// `dark`, `light` ou `system`.
    pub theme: String,
    /// `rixs`, `carmim` ou `brasa`.
    pub accent: String,
    /// Downloads ao mesmo tempo (1 a 64).
    pub concurrent_downloads: usize,
    /// O que fazer com o launcher ao abrir o jogo: `keep`, `minimize` ou `close`.
    pub on_launch: String,
    /// Canal de atualização: `stable`, `beta` ou `nightly`.
    pub update_channel: String,
    /// O usuário já passou pelas telas de boas-vindas.
    pub onboarding_completed: bool,
    /// Último perfil usado.
    pub last_profile: Option<String>,
    /// Reduzir animações da interface.
    pub reduce_motion: bool,
    /// Escala da interface em % (80 a 150).
    pub ui_scale: u32,
    /// Capa escolhida no Armário (`none`, `rixs`, `carbono`, `brasa`, `brasil`, `rixs-animada`).
    pub cape: String,
    /// Chapéu (`none`, `cartola`, `coroa`).
    pub hat: String,
    /// Asas (`none`, `rixs`, `anjo`).
    pub wings: String,
    /// Skin local (nome do arquivo em `skins/`) para contas offline.
    pub skin: Option<String>,
    /// `classic` ou `slim`.
    pub skin_model: String,
}

impl Default for LauncherSettings {
    fn default() -> Self {
        Self {
            schema_version: SCHEMA_VERSION,
            locale: None,
            theme: "dark".into(),
            accent: "rixs".into(),
            concurrent_downloads: 16,
            on_launch: "keep".into(),
            update_channel: "stable".into(),
            onboarding_completed: false,
            last_profile: None,
            reduce_motion: false,
            ui_scale: 100,
            cape: "rixs".into(),
            hat: "none".into(),
            wings: "none".into(),
            skin: None,
            skin_model: "classic".into(),
        }
    }
}

#[derive(Debug, thiserror::Error)]
pub enum SettingsError {
    #[error("erro ao ler ou gravar as configurações: {0}")]
    Io(#[from] std::io::Error),
    #[error("launcher.json inválido: {0}")]
    Json(#[from] serde_json::Error),
    #[error("launcher.json é de uma versão mais nova do launcher (schemaVersion {0})")]
    TooNew(u32),
}

impl LauncherSettings {
    /// Lê `launcher.json`, aplicando migrações. Se não existir, devolve o padrão.
    ///
    /// # Errors
    /// Arquivo ilegível, JSON inválido ou `schemaVersion` mais novo que o suportado.
    pub fn load(path: &Path) -> Result<Self, SettingsError> {
        let text = match std::fs::read_to_string(path) {
            Ok(t) => t,
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => return Ok(Self::default()),
            Err(e) => return Err(e.into()),
        };
        let raw: serde_json::Value = serde_json::from_str(&text)?;
        let migrated = migrate(raw)?;
        let mut settings: Self = serde_json::from_value(migrated)?;
        settings.concurrent_downloads = settings.concurrent_downloads.clamp(1, 64);
        settings.ui_scale = settings.ui_scale.clamp(80, 150);
        Ok(settings)
    }

    /// Grava de forma atômica.
    ///
    /// # Errors
    /// Erro de E/S.
    pub fn save(&self, path: &Path) -> Result<(), SettingsError> {
        let mut text = serde_json::to_string_pretty(self)?;
        text.push('\n');
        write_atomic(path, text.as_bytes())?;
        Ok(())
    }
}

/// Aplica as migrações `vN -> vN+1` até a versão atual.
fn migrate(mut value: serde_json::Value) -> Result<serde_json::Value, SettingsError> {
    let version = value
        .get("schemaVersion")
        .and_then(serde_json::Value::as_u64)
        .map_or(0, |v| u32::try_from(v).unwrap_or(u32::MAX));
    if version > SCHEMA_VERSION {
        return Err(SettingsError::TooNew(version));
    }
    // v0 (sem schemaVersion) -> v1: só marca a versão. Novas migrações entram aqui, em ordem.
    if version < 1
        && let Some(obj) = value.as_object_mut()
    {
        obj.insert("schemaVersion".into(), 1.into());
    }
    Ok(value)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn missing_file_gives_defaults() {
        let dir = tempfile::tempdir().unwrap();
        let s = LauncherSettings::load(&dir.path().join("launcher.json")).unwrap();
        assert_eq!(s, LauncherSettings::default());
        assert_eq!(s.concurrent_downloads, 16);
    }

    #[test]
    fn roundtrip_and_clamp() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("launcher.json");
        let s = LauncherSettings {
            concurrent_downloads: 500,
            locale: Some("es-ES".into()),
            ..Default::default()
        };
        s.save(&path).unwrap();
        let loaded = LauncherSettings::load(&path).unwrap();
        assert_eq!(loaded.concurrent_downloads, 64);
        assert_eq!(loaded.locale.as_deref(), Some("es-ES"));
    }

    #[test]
    fn migrates_v0_and_rejects_future() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("launcher.json");
        std::fs::write(&path, r#"{"theme":"light"}"#).unwrap();
        let s = LauncherSettings::load(&path).unwrap();
        assert_eq!(s.schema_version, 1);
        assert_eq!(s.theme, "light");
        std::fs::write(&path, r#"{"schemaVersion":99}"#).unwrap();
        assert!(matches!(
            LauncherSettings::load(&path),
            Err(SettingsError::TooNew(99))
        ));
    }
}
