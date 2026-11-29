//! Lista de contas (`accounts.json`, só dados públicos) e sessões prontas para o jogo.
//! Contas Microsoft e offline ficam juntas na mesma lista.

use crate::AccountKind;
use crate::config::MsaConfig;
use crate::error::AuthError;
use crate::oauth::{MsaTokens, OAuth};
use crate::offline::OfflineAccount;
use crate::vault::{SecretVault, StoredSecret};
use crate::xbox::{MinecraftSession, minecraft_session};
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};

/// Versão atual do formato de `accounts.json`.
pub const SCHEMA_VERSION: u32 = 1;

/// Uma conta na lista. Nunca guarda tokens.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Account {
    /// `offline-<uuid>` ou `msa-<uuid>`.
    pub id: String,
    pub kind: AccountKind,
    pub name: String,
    /// UUID com hífens.
    pub uuid: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AccountsFile {
    pub schema_version: u32,
    #[serde(default)]
    pub selected: Option<String>,
    #[serde(default)]
    pub accounts: Vec<Account>,
}

impl Default for AccountsFile {
    fn default() -> Self {
        Self {
            schema_version: SCHEMA_VERSION,
            selected: None,
            accounts: Vec::new(),
        }
    }
}

/// Dados para montar o comando do jogo.
#[derive(Clone, PartialEq, Eq)]
pub struct GameSession {
    pub name: String,
    pub uuid: String,
    pub access_token: String,
    /// `msa` ou `legacy`.
    pub user_type: String,
}

impl std::fmt::Debug for GameSession {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("GameSession")
            .field("name", &self.name)
            .field("uuid", &self.uuid)
            .field("access_token", &"<oculto>")
            .field("user_type", &self.user_type)
            .finish()
    }
}

fn now_secs() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map_or(0, |d| d.as_secs())
}

/// Gerencia contas, cofre e renovação silenciosa.
pub struct AccountManager<V: SecretVault> {
    path: PathBuf,
    pub vault: V,
    pub http: reqwest::Client,
    pub config: MsaConfig,
}

impl<V: SecretVault> AccountManager<V> {
    #[must_use]
    pub fn new(path: impl Into<PathBuf>, vault: V, config: MsaConfig) -> Self {
        Self {
            path: path.into(),
            vault,
            http: rixs_core::http::client(),
            config,
        }
    }

    #[must_use]
    pub fn path(&self) -> &Path {
        &self.path
    }

    /// Lê `accounts.json` (vazio se não existir).
    ///
    /// # Errors
    /// Arquivo ilegível ou de versão mais nova.
    pub fn load(&self) -> Result<AccountsFile, AuthError> {
        let text = match std::fs::read_to_string(&self.path) {
            Ok(t) => t,
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => {
                return Ok(AccountsFile::default());
            }
            Err(e) => return Err(AuthError::Store(e.to_string())),
        };
        let file: AccountsFile =
            serde_json::from_str(&text).map_err(|e| AuthError::Store(e.to_string()))?;
        if file.schema_version > SCHEMA_VERSION {
            return Err(AuthError::Store(format!(
                "schemaVersion {} é de um launcher mais novo",
                file.schema_version
            )));
        }
        Ok(file)
    }

    fn save(&self, file: &AccountsFile) -> Result<(), AuthError> {
        let mut text =
            serde_json::to_string_pretty(file).map_err(|e| AuthError::Store(e.to_string()))?;
        text.push('\n');
        rixs_core::fsutil::write_atomic(&self.path, text.as_bytes())
            .map_err(|e| AuthError::Store(e.to_string()))
    }

    fn upsert(&self, account: Account) -> Result<Account, AuthError> {
        let mut file = self.load()?;
        file.accounts.retain(|a| a.id != account.id);
        file.accounts.push(account.clone());
        file.selected = Some(account.id.clone());
        self.save(&file)?;
        Ok(account)
    }

    /// Acha uma conta pelo id ou pelo nome (sem diferenciar maiúsculas).
    ///
    /// # Errors
    /// Não encontrada ou nome repetido.
    pub fn find(&self, name_or_id: &str) -> Result<Account, AuthError> {
        let file = self.load()?;
        if let Some(a) = file.accounts.iter().find(|a| a.id == name_or_id) {
            return Ok(a.clone());
        }
        let matches: Vec<&Account> = file
            .accounts
            .iter()
            .filter(|a| a.name.eq_ignore_ascii_case(name_or_id))
            .collect();
        match matches.as_slice() {
            [] => Err(AuthError::AccountNotFound(name_or_id.to_owned())),
            [one] => Ok((*one).clone()),
            many => Err(AuthError::Ambiguous {
                name: name_or_id.to_owned(),
                ids: many.iter().map(|a| a.id.clone()).collect(),
            }),
        }
    }

    /// Adiciona (ou seleciona) uma conta offline.
    ///
    /// # Errors
    /// Nick inválido ou erro ao gravar.
    pub fn add_offline(&self, nick: &str) -> Result<Account, AuthError> {
        let offline = OfflineAccount::new(nick)?;
        self.upsert(Account {
            id: format!("offline-{}", offline.uuid),
            kind: AccountKind::Offline,
            name: offline.nick,
            uuid: offline.uuid,
        })
    }

    async fn store_from_tokens(
        &self,
        tokens: MsaTokens,
    ) -> Result<(Account, MinecraftSession), AuthError> {
        let session = minecraft_session(&self.http, &self.config, &tokens.access_token).await?;
        let account = Account {
            id: format!("msa-{}", session.uuid),
            kind: AccountKind::Microsoft,
            name: session.name.clone(),
            uuid: session.uuid.clone(),
        };
        self.vault.set(
            &account.id,
            &StoredSecret {
                refresh_token: tokens.refresh_token,
                minecraft_token: Some(session.access_token.clone()),
                minecraft_expires_at: session.expires_at,
            },
        )?;
        Ok((self.upsert(account)?, session))
    }

    /// Termina um login Microsoft (navegador ou device code) e salva a conta.
    ///
    /// # Errors
    /// Qualquer erro da cadeia Xbox/Minecraft ou do cofre.
    pub async fn add_microsoft(&self, tokens: MsaTokens) -> Result<Account, AuthError> {
        Ok(self.store_from_tokens(tokens).await?.0)
    }

    /// Cliente OAuth com a configuração deste gerenciador.
    #[must_use]
    pub fn oauth(&self) -> OAuth<'_> {
        OAuth {
            http: &self.http,
            config: &self.config,
        }
    }

    /// Sessão pronta para o jogo. Contas Microsoft renovam o token sozinhas quando falta pouco
    /// para expirar.
    ///
    /// # Errors
    /// Sessão expirada (precisa entrar de novo), rede ou cofre.
    pub async fn session(&self, name_or_id: &str) -> Result<GameSession, AuthError> {
        let account = self.find(name_or_id)?;
        if account.kind == AccountKind::Offline {
            return Ok(GameSession {
                name: account.name,
                uuid: account.uuid,
                access_token: "0".into(),
                user_type: "legacy".into(),
            });
        }
        let secret = self
            .vault
            .get(&account.id)?
            .ok_or_else(|| AuthError::SessionExpired {
                name: account.name.clone(),
            })?;
        let margin = self.config.renew_margin.as_secs();
        if let Some(token) = &secret.minecraft_token
            && secret.minecraft_expires_at > now_secs() + margin
        {
            return Ok(GameSession {
                name: account.name,
                uuid: account.uuid,
                access_token: token.clone(),
                user_type: "msa".into(),
            });
        }
        let tokens = self
            .oauth()
            .refresh(&secret.refresh_token, &account.name)
            .await?;
        let (account, session) = self.store_from_tokens(tokens).await?;
        Ok(GameSession {
            name: account.name,
            uuid: account.uuid,
            access_token: session.access_token,
            user_type: "msa".into(),
        })
    }

    /// Escolhe a conta usada para jogar.
    ///
    /// # Errors
    /// Não encontrada ou erro de disco.
    pub fn select(&self, name_or_id: &str) -> Result<Account, AuthError> {
        let account = self.find(name_or_id)?;
        let mut file = self.load()?;
        file.selected = Some(account.id.clone());
        self.save(&file)?;
        Ok(account)
    }

    /// Remove a conta e apaga os segredos dela ("sair e esquecer").
    ///
    /// # Errors
    /// Não encontrada, cofre ou disco.
    pub fn remove(&self, name_or_id: &str) -> Result<Account, AuthError> {
        let account = self.find(name_or_id)?;
        self.vault.delete(&account.id)?;
        let mut file = self.load()?;
        file.accounts.retain(|a| a.id != account.id);
        if file.selected.as_deref() == Some(account.id.as_str()) {
            file.selected = file.accounts.first().map(|a| a.id.clone());
        }
        self.save(&file)?;
        Ok(account)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::testing::{FakeMicrosoft, Scenario};
    use crate::vault::MemoryVault;
    use std::time::Duration;

    async fn manager(
        dir: &Path,
        scenario: Scenario,
    ) -> (AccountManager<MemoryVault>, FakeMicrosoft) {
        let fake = FakeMicrosoft::start(scenario).await;
        let config = MsaConfig {
            client_id: Some("00000000-0000-4000-8000-0000000000ab".into()),
            endpoints: fake.endpoints(),
            device_poll_floor: Duration::from_millis(5),
            ..MsaConfig::default()
        };
        (
            AccountManager::new(dir.join("accounts.json"), MemoryVault::default(), config),
            fake,
        )
    }

    #[tokio::test]
    async fn device_code_login_end_to_end() {
        let dir = tempfile::tempdir().unwrap();
        let (m, fake) = manager(dir.path(), Scenario::default()).await;
        let device = m.oauth().start_device_code().await.unwrap();
        assert_eq!(device.user_code, "RIXS-1234");
        let tokens = m.oauth().poll_device_code(&device).await.unwrap();
        let account = m.add_microsoft(tokens).await.unwrap();
        assert_eq!(account.name, "JogadorTeste");
        assert_eq!(account.uuid, "de04255c-6f03-3dd2-a1c5-f87c5629ba10");
        assert_eq!(account.kind, AccountKind::Microsoft);
        // accounts.json não tem nenhum token.
        let text = std::fs::read_to_string(dir.path().join("accounts.json")).unwrap();
        assert!(!text.contains("token"), "{text}");
        assert!(!text.contains(crate::testing::MC_TOKEN));
        // Sessão reaproveita o token do Minecraft sem chamar a Microsoft de novo.
        let before = fake.hits("/oauth/token");
        let s = m.session("JogadorTeste").await.unwrap();
        assert_eq!(s.access_token, crate::testing::MC_TOKEN);
        assert_eq!(s.user_type, "msa");
        assert_eq!(fake.hits("/oauth/token"), before);
        assert!(!format!("{s:?}").contains(crate::testing::MC_TOKEN));
    }

    #[tokio::test]
    async fn renews_silently_when_minecraft_token_expired() {
        let dir = tempfile::tempdir().unwrap();
        let (m, fake) = manager(dir.path(), Scenario::default()).await;
        let tokens = m
            .oauth()
            .refresh(crate::testing::VALID_REFRESH, "x")
            .await
            .unwrap();
        let account = m.add_microsoft(tokens).await.unwrap();
        let mut secret = m.vault.get(&account.id).unwrap().unwrap();
        secret.minecraft_expires_at = 0;
        m.vault.set(&account.id, &secret).unwrap();
        let before = fake.hits("/oauth/token");
        m.session(&account.id).await.unwrap();
        assert_eq!(fake.hits("/oauth/token"), before + 1);
        assert!(
            m.vault
                .get(&account.id)
                .unwrap()
                .unwrap()
                .minecraft_expires_at
                > 0
        );
    }

    #[tokio::test]
    async fn expired_refresh_asks_to_login_again() {
        let dir = tempfile::tempdir().unwrap();
        let (m, _fake) = manager(dir.path(), Scenario::default()).await;
        let err = m
            .oauth()
            .refresh("refresh-revogado", "Ana")
            .await
            .unwrap_err();
        assert!(err.needs_relogin());
        assert!(err.to_string().contains("Ana"));
    }

    #[tokio::test]
    async fn every_xsts_error_is_translated() {
        for code in [
            2_148_916_233u64,
            2_148_916_235,
            2_148_916_236,
            2_148_916_237,
            2_148_916_238,
        ] {
            let dir = tempfile::tempdir().unwrap();
            let (m, _fake) = manager(
                dir.path(),
                Scenario {
                    xsts_error: Some(code),
                    ..Scenario::default()
                },
            )
            .await;
            let tokens = m
                .oauth()
                .refresh(crate::testing::VALID_REFRESH, "x")
                .await
                .unwrap();
            let err = m.add_microsoft(tokens).await.unwrap_err();
            match &err {
                AuthError::Xsts { code: c, .. } => assert_eq!(*c, code),
                other => panic!("esperava XSTS, veio {other:?}"),
            }
            assert!(!err.to_string().contains('{'));
            assert!(m.load().unwrap().accounts.is_empty());
        }
    }

    #[tokio::test]
    async fn account_without_the_game() {
        let dir = tempfile::tempdir().unwrap();
        let (m, _fake) = manager(
            dir.path(),
            Scenario {
                owns_game: false,
                ..Scenario::default()
            },
        )
        .await;
        let tokens = m
            .oauth()
            .refresh(crate::testing::VALID_REFRESH, "x")
            .await
            .unwrap();
        let err = m.add_microsoft(tokens).await.unwrap_err();
        assert!(matches!(err, AuthError::NoGame));
        assert!(err.to_string().contains("minecraft.net"));
    }

    #[tokio::test]
    async fn client_id_not_approved_by_mojang() {
        let dir = tempfile::tempdir().unwrap();
        let (m, _fake) = manager(
            dir.path(),
            Scenario {
                approved: false,
                ..Scenario::default()
            },
        )
        .await;
        let tokens = m
            .oauth()
            .refresh(crate::testing::VALID_REFRESH, "x")
            .await
            .unwrap();
        assert!(matches!(
            m.add_microsoft(tokens).await,
            Err(AuthError::NotApproved)
        ));
    }

    #[tokio::test]
    async fn browser_login_with_pkce() {
        let dir = tempfile::tempdir().unwrap();
        let (m, _fake) = manager(dir.path(), Scenario::default()).await;
        let http = reqwest::Client::new();
        let tokens = m
            .oauth()
            .login_with_browser(crate::i18n::Locale::PtBr, |url| {
                // Simula o navegador: a página falsa da Microsoft devolve para o loopback.
                let url = url.to_owned();
                let http = http.clone();
                tokio::spawn(async move {
                    let resp = http.get(&url).send().await.unwrap();
                    assert!(resp.status().is_success());
                });
            })
            .await
            .unwrap();
        let account = m.add_microsoft(tokens).await.unwrap();
        assert_eq!(account.name, "JogadorTeste");
    }

    #[tokio::test]
    async fn mixes_offline_and_microsoft_and_removes() {
        let dir = tempfile::tempdir().unwrap();
        let (m, _fake) = manager(dir.path(), Scenario::default()).await;
        m.add_offline("Kevinho").unwrap();
        let tokens = m
            .oauth()
            .refresh(crate::testing::VALID_REFRESH, "x")
            .await
            .unwrap();
        let msa = m.add_microsoft(tokens).await.unwrap();
        let file = m.load().unwrap();
        assert_eq!(file.accounts.len(), 2);
        assert_eq!(file.selected.as_deref(), Some(msa.id.as_str()));
        let off = m.session("kevinho").await.unwrap();
        assert_eq!(off.access_token, "0");
        assert_eq!(off.user_type, "legacy");
        m.remove("JogadorTeste").unwrap();
        assert!(m.vault.get(&msa.id).unwrap().is_none());
        assert_eq!(m.load().unwrap().accounts.len(), 1);
        assert!(matches!(
            m.find("ninguem"),
            Err(AuthError::AccountNotFound(_))
        ));
        assert!(m.add_offline("a b").is_err());
    }
}
