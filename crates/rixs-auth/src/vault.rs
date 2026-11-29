//! Cofre de segredos: Windows Credential Manager, macOS Keychain ou Linux Secret Service.
//! Os tokens nunca vão para arquivos comuns nem para logs.

use crate::error::AuthError;
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::fmt;
use std::sync::Mutex;

/// Nome do serviço no cofre do sistema.
pub const SERVICE: &str = "dev.rixsclient.launcher";

/// O que guardamos no cofre para cada conta Microsoft.
#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct StoredSecret {
    pub refresh_token: String,
    /// Último token do Minecraft, reaproveitado enquanto vale.
    #[serde(default)]
    pub minecraft_token: Option<String>,
    #[serde(default)]
    pub minecraft_expires_at: u64,
}

impl fmt::Debug for StoredSecret {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("StoredSecret")
            .field("refresh_token", &"<oculto>")
            .field(
                "minecraft_token",
                &self.minecraft_token.as_ref().map(|_| "<oculto>"),
            )
            .field("minecraft_expires_at", &self.minecraft_expires_at)
            .finish()
    }
}

/// Um lugar seguro para guardar segredos por conta.
pub trait SecretVault: Send + Sync {
    /// # Errors
    /// Cofre indisponível.
    fn get(&self, account_id: &str) -> Result<Option<StoredSecret>, AuthError>;
    /// # Errors
    /// Cofre indisponível.
    fn set(&self, account_id: &str, secret: &StoredSecret) -> Result<(), AuthError>;
    /// # Errors
    /// Cofre indisponível.
    fn delete(&self, account_id: &str) -> Result<(), AuthError>;
}

/// Cofre do sistema operacional.
#[derive(Debug, Default, Clone, Copy)]
pub struct KeyringVault;

fn vault_err(e: &keyring::Error) -> AuthError {
    AuthError::Vault(e.to_string())
}

impl SecretVault for KeyringVault {
    fn get(&self, account_id: &str) -> Result<Option<StoredSecret>, AuthError> {
        let entry = keyring::Entry::new(SERVICE, account_id).map_err(|e| vault_err(&e))?;
        match entry.get_password() {
            Ok(text) => serde_json::from_str(&text)
                .map(Some)
                .map_err(|_| AuthError::Vault("segredo ilegível".into())),
            Err(keyring::Error::NoEntry) => Ok(None),
            Err(e) => Err(vault_err(&e)),
        }
    }

    fn set(&self, account_id: &str, secret: &StoredSecret) -> Result<(), AuthError> {
        let entry = keyring::Entry::new(SERVICE, account_id).map_err(|e| vault_err(&e))?;
        let text = serde_json::to_string(secret).map_err(|e| AuthError::Vault(e.to_string()))?;
        entry.set_password(&text).map_err(|e| vault_err(&e))
    }

    fn delete(&self, account_id: &str) -> Result<(), AuthError> {
        let entry = keyring::Entry::new(SERVICE, account_id).map_err(|e| vault_err(&e))?;
        match entry.delete_credential() {
            Ok(()) | Err(keyring::Error::NoEntry) => Ok(()),
            Err(e) => Err(vault_err(&e)),
        }
    }
}

/// Cofre em memória, para testes e para a interface em modo de desenvolvimento.
#[derive(Default)]
pub struct MemoryVault {
    items: Mutex<HashMap<String, StoredSecret>>,
}

impl fmt::Debug for MemoryVault {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("MemoryVault").finish_non_exhaustive()
    }
}

impl SecretVault for MemoryVault {
    fn get(&self, account_id: &str) -> Result<Option<StoredSecret>, AuthError> {
        Ok(self
            .items
            .lock()
            .map_err(|_| AuthError::Vault("cofre travado".into()))?
            .get(account_id)
            .cloned())
    }
    fn set(&self, account_id: &str, secret: &StoredSecret) -> Result<(), AuthError> {
        self.items
            .lock()
            .map_err(|_| AuthError::Vault("cofre travado".into()))?
            .insert(account_id.to_owned(), secret.clone());
        Ok(())
    }
    fn delete(&self, account_id: &str) -> Result<(), AuthError> {
        self.items
            .lock()
            .map_err(|_| AuthError::Vault("cofre travado".into()))?
            .remove(account_id);
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn memory_vault_roundtrip_and_debug_hides_tokens() {
        let v = MemoryVault::default();
        let s = StoredSecret {
            refresh_token: "REFRESH-SECRETO".into(),
            minecraft_token: Some("MC-SECRETO".into()),
            minecraft_expires_at: 5,
        };
        v.set("a", &s).unwrap();
        assert_eq!(v.get("a").unwrap(), Some(s.clone()));
        let dbg = format!("{s:?}");
        assert!(!dbg.contains("SECRETO"));
        v.delete("a").unwrap();
        assert_eq!(v.get("a").unwrap(), None);
    }
}
