//! Perfis (instâncias): `instances/<id>/profile.json`, cada um com a própria pasta de jogo.
//! Apagar manda para a lixeira (`instances/.trash`), que é limpa depois de 7 dias.

use crate::fsutil::write_atomic;
use crate::jvm::JvmPreset;
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};
use std::time::{Duration, SystemTime};

/// Versão atual do formato de `profile.json`.
pub const SCHEMA_VERSION: u32 = 1;
const TRASH: &str = ".trash";
const TRASH_DAYS: u64 = 7;

/// Tipo do perfil.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "kebab-case")]
pub enum ProfileKind {
    /// Rixs Client (1.8.9 + mods do Rixs Client).
    Rixs,
    /// Minecraft puro.
    Vanilla,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Profile {
    pub schema_version: u32,
    pub id: String,
    pub name: String,
    pub kind: ProfileKind,
    pub minecraft_version: String,
    /// `vanilla`, `legacy-fabric` ou `optifine`. Perfis do Rixs Client usam sempre `rixs`
    /// (LaunchWrapper + OptiFine + mod), com a versão do OptiFine em `loader_version`.
    pub loader: String,
    /// Versão do loader (Legacy Fabric) ou do OptiFine (`HD_U_M5`). `None` = a estável mais nova.
    pub loader_version: Option<String>,
    /// Nome de um ícone embutido (`sword`, `bed`, `grass`...).
    pub icon: String,
    /// Cor de destaque do card (hex).
    pub color: String,
    pub ram_min_mb: u32,
    pub ram_max_mb: u32,
    pub jvm_preset: JvmPreset,
    pub extra_jvm_args: Vec<String>,
    pub extra_game_args: Vec<String>,
    pub resolution: Option<(u32, u32)>,
    pub fullscreen: bool,
    /// Servidor para entrar direto (`host:porta`).
    pub quick_play: Option<String>,
    pub pinned: bool,
    /// Modo Batata: grava um options.txt leve antes de abrir o jogo.
    pub potato_mode: bool,
    /// Segundos desde 1970.
    pub created_at: u64,
    pub last_played_at: Option<u64>,
}

impl Profile {
    /// Loader que vale de fato: o Rixs Client sempre roda sobre o Legacy Fabric.
    #[must_use]
    pub fn effective_loader(&self) -> &str {
        if self.kind == ProfileKind::Rixs {
            "rixs"
        } else {
            &self.loader
        }
    }
}

impl Default for Profile {
    fn default() -> Self {
        Self {
            schema_version: SCHEMA_VERSION,
            id: String::new(),
            name: String::new(),
            kind: ProfileKind::Vanilla,
            minecraft_version: "1.8.9".into(),
            loader: "vanilla".into(),
            loader_version: None,
            icon: "grass".into(),
            color: "#FF2E4D".into(),
            ram_min_mb: 512,
            ram_max_mb: 2048,
            jvm_preset: JvmPreset::Balanced,
            extra_jvm_args: Vec::new(),
            extra_game_args: Vec::new(),
            resolution: None,
            fullscreen: false,
            quick_play: None,
            pinned: false,
            potato_mode: false,
            created_at: 0,
            last_played_at: None,
        }
    }
}

#[derive(Debug, thiserror::Error)]
pub enum ProfileError {
    #[error("erro de disco: {0}")]
    Io(#[from] std::io::Error),
    #[error("perfil inválido: {0}")]
    Json(#[from] serde_json::Error),
    #[error("perfil não encontrado: {0}")]
    NotFound(String),
    #[error("o nome do perfil não pode ficar vazio")]
    EmptyName,
    #[error("o perfil é de uma versão mais nova do launcher")]
    TooNew,
}

fn now() -> u64 {
    SystemTime::now()
        .duration_since(SystemTime::UNIX_EPOCH)
        .map_or(0, |d| d.as_secs())
}

/// Id seguro para pasta a partir do nome (`PvP 1.8!` → `pvp-1-8`), com sufixo se já existir.
fn slug(name: &str) -> String {
    let mut out = String::new();
    for c in name.chars() {
        let c = match c {
            'á' | 'à' | 'â' | 'ã' | 'ä' | 'Á' | 'À' | 'Â' | 'Ã' => 'a',
            'é' | 'ê' | 'É' | 'Ê' => 'e',
            'í' | 'Í' => 'i',
            'ó' | 'ô' | 'õ' | 'Ó' | 'Ô' | 'Õ' => 'o',
            'ú' | 'ü' | 'Ú' => 'u',
            'ç' | 'Ç' => 'c',
            other => other,
        };
        if c.is_ascii_alphanumeric() {
            out.push(c.to_ascii_lowercase());
        } else if !out.ends_with('-') && !out.is_empty() {
            out.push('-');
        }
    }
    let out = out
        .trim_end_matches('-')
        .chars()
        .take(40)
        .collect::<String>();
    if out.is_empty() { "perfil".into() } else { out }
}

/// Perfis guardados numa pasta `instances/`.
#[derive(Debug, Clone)]
pub struct ProfileStore {
    root: PathBuf,
}

impl ProfileStore {
    #[must_use]
    pub fn new(instances_dir: impl Into<PathBuf>) -> Self {
        Self {
            root: instances_dir.into(),
        }
    }

    /// Pasta do jogo do perfil (mods, mundos, `options.txt`...).
    #[must_use]
    pub fn game_dir(&self, id: &str) -> PathBuf {
        self.root.join(id)
    }

    fn file(&self, id: &str) -> PathBuf {
        self.root.join(id).join("profile.json")
    }

    /// Lista os perfis: fixados primeiro, depois os jogados mais recentemente.
    /// Também limpa a lixeira com mais de 7 dias.
    ///
    /// # Errors
    /// Erro de disco.
    pub fn list(&self) -> Result<Vec<Profile>, ProfileError> {
        self.purge_trash(Duration::from_secs(TRASH_DAYS * 86_400))?;
        let mut out = Vec::new();
        let Ok(entries) = std::fs::read_dir(&self.root) else {
            return Ok(out);
        };
        for entry in entries.flatten() {
            let name = entry.file_name().to_string_lossy().into_owned();
            if name.starts_with('.') {
                continue;
            }
            match self.get(&name) {
                Ok(p) => out.push(p),
                Err(e) => tracing::warn!("perfil {name} ignorado: {e}"),
            }
        }
        out.sort_by(|a, b| {
            b.pinned
                .cmp(&a.pinned)
                .then(b.last_played_at.cmp(&a.last_played_at))
                .then(a.name.to_lowercase().cmp(&b.name.to_lowercase()))
        });
        Ok(out)
    }

    /// # Errors
    /// Não encontrado ou ilegível.
    pub fn get(&self, id: &str) -> Result<Profile, ProfileError> {
        if id.is_empty() || id.contains(['/', '\\']) || id.starts_with('.') {
            return Err(ProfileError::NotFound(id.into()));
        }
        let text = std::fs::read_to_string(self.file(id)).map_err(|e| {
            if e.kind() == std::io::ErrorKind::NotFound {
                ProfileError::NotFound(id.into())
            } else {
                ProfileError::Io(e)
            }
        })?;
        let profile: Profile = serde_json::from_str(&text)?;
        if profile.schema_version > SCHEMA_VERSION {
            return Err(ProfileError::TooNew);
        }
        Ok(profile)
    }

    /// Cria um perfil novo; o id é gerado a partir do nome.
    ///
    /// # Errors
    /// Nome vazio ou erro de disco.
    pub fn create(&self, mut profile: Profile) -> Result<Profile, ProfileError> {
        profile.name = profile.name.trim().to_owned();
        if profile.name.is_empty() {
            return Err(ProfileError::EmptyName);
        }
        let base = slug(&profile.name);
        let mut id = base.clone();
        let mut n = 2;
        while self.root.join(&id).exists() {
            id = format!("{base}-{n}");
            n += 1;
        }
        profile.id = id;
        profile.schema_version = SCHEMA_VERSION;
        profile.created_at = now();
        profile.last_played_at = None;
        self.save(&profile)?;
        Ok(profile)
    }

    /// Grava alterações de um perfil existente.
    ///
    /// # Errors
    /// Não encontrado, nome vazio ou erro de disco.
    pub fn save(&self, profile: &Profile) -> Result<(), ProfileError> {
        if profile.name.trim().is_empty() {
            return Err(ProfileError::EmptyName);
        }
        let mut text = serde_json::to_string_pretty(profile)?;
        text.push('\n');
        write_atomic(&self.file(&profile.id), text.as_bytes())?;
        Ok(())
    }

    /// Duplica configurações (não copia mundos nem mods).
    ///
    /// # Errors
    /// Não encontrado ou erro de disco.
    pub fn duplicate(&self, id: &str, new_name: &str) -> Result<Profile, ProfileError> {
        let mut copy = self.get(id)?;
        copy.name = new_name.into();
        copy.pinned = false;
        self.create(copy)
    }

    /// Marca a hora em que o perfil foi jogado.
    ///
    /// # Errors
    /// Não encontrado ou erro de disco.
    pub fn touch(&self, id: &str) -> Result<(), ProfileError> {
        let mut p = self.get(id)?;
        p.last_played_at = Some(now());
        self.save(&p)
    }

    /// Manda para a lixeira (recuperável por 7 dias).
    ///
    /// # Errors
    /// Não encontrado ou erro de disco.
    pub fn delete(&self, id: &str) -> Result<(), ProfileError> {
        self.get(id)?;
        let trash = self.root.join(TRASH);
        std::fs::create_dir_all(&trash)?;
        let target = trash.join(format!("{id}-{}", now()));
        std::fs::rename(self.root.join(id), target)?;
        Ok(())
    }

    fn purge_trash(&self, max_age: Duration) -> Result<(), ProfileError> {
        let Ok(entries) = std::fs::read_dir(self.root.join(TRASH)) else {
            return Ok(());
        };
        let limit = SystemTime::now()
            .checked_sub(max_age)
            .unwrap_or(SystemTime::UNIX_EPOCH);
        for entry in entries.flatten() {
            let old = entry
                .metadata()
                .and_then(|m| m.modified())
                .is_ok_and(|t| t < limit);
            if old {
                std::fs::remove_dir_all(entry.path())?;
            }
        }
        Ok(())
    }

    /// Garante que exista o perfil padrão "Rixs Client 1.8.9" e devolve a lista.
    ///
    /// # Errors
    /// Erro de disco.
    pub fn ensure_default(&self, ram_max_mb: u32) -> Result<Vec<Profile>, ProfileError> {
        let list = self.list()?;
        if list.iter().any(|p| p.kind == ProfileKind::Rixs) {
            return Ok(list);
        }
        self.create(Profile {
            name: "Rixs Client 1.8.9".into(),
            kind: ProfileKind::Rixs,
            loader: "legacy-fabric".into(),
            icon: "sword".into(),
            ram_max_mb,
            pinned: true,
            ..Profile::default()
        })?;
        self.list()
    }

    #[must_use]
    pub fn root(&self) -> &Path {
        &self.root
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn slugs() {
        assert_eq!(slug("PvP 1.8!"), "pvp-1-8");
        assert_eq!(slug("Mundão Ação"), "mundao-acao");
        assert_eq!(slug("!!!"), "perfil");
    }

    #[test]
    fn crud_and_trash() {
        let dir = tempfile::tempdir().unwrap();
        let store = ProfileStore::new(dir.path());
        assert!(store.list().unwrap().is_empty());
        let list = store.ensure_default(2048).unwrap();
        assert_eq!(list.len(), 1);
        assert_eq!(list[0].kind, ProfileKind::Rixs);
        assert_eq!(list[0].id, "rixs-client-1-8-9");
        assert!(store.ensure_default(2048).unwrap().len() == 1);

        let a = store
            .create(Profile {
                name: "PvP".into(),
                ..Profile::default()
            })
            .unwrap();
        let b = store
            .create(Profile {
                name: "PvP".into(),
                ..Profile::default()
            })
            .unwrap();
        assert_eq!((a.id.as_str(), b.id.as_str()), ("pvp", "pvp-2"));
        assert!(matches!(
            store.create(Profile {
                name: "  ".into(),
                ..Profile::default()
            }),
            Err(ProfileError::EmptyName)
        ));

        store.touch("pvp-2").unwrap();
        let ids: Vec<String> = store.list().unwrap().into_iter().map(|p| p.id).collect();
        assert_eq!(ids, ["rixs-client-1-8-9", "pvp-2", "pvp"]);

        let dup = store.duplicate("pvp", "Cópia").unwrap();
        assert_eq!(dup.id, "copia");
        store.delete("pvp").unwrap();
        assert!(matches!(store.get("pvp"), Err(ProfileError::NotFound(_))));
        assert_eq!(
            std::fs::read_dir(dir.path().join(".trash"))
                .unwrap()
                .count(),
            1
        );
        store.purge_trash(Duration::ZERO).unwrap();
        assert_eq!(
            std::fs::read_dir(dir.path().join(".trash"))
                .unwrap()
                .count(),
            0
        );
        assert!(matches!(store.get("../x"), Err(ProfileError::NotFound(_))));
    }
}
