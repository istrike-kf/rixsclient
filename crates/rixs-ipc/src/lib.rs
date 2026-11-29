//! Protocolo local entre o launcher e o client dentro do jogo.
//!
//! O launcher abre um servidor só em `127.0.0.1` (porta aleatória) e passa ao jogo, por variável
//! de ambiente, o endereço e um segredo de uso único (32 bytes). O jogo conecta, manda o segredo
//! (`hello`) e depois avisa o estado (`status`). Qualquer conexão sem o segredo certo é fechada.
//!
//! O esquema das mensagens está em `shared/ipc-schema/ipc.schema.json`.

use serde::{Deserialize, Serialize};
use std::time::Duration;
use tokio::io::{AsyncBufReadExt, AsyncWriteExt, BufReader};
use tokio::net::TcpListener;
use tokio::sync::mpsc;

/// Versão atual do protocolo IPC. Deve bater com `shared/ipc-schema/ipc.schema.json`.
pub const PROTOCOL_VERSION: u32 = 1;
/// Variável de ambiente com o endereço local.
pub const ENV_IPC_PATH: &str = "RIXSCLIENT_IPC_PATH";
/// Variável de ambiente com o segredo de uso único.
pub const ENV_IPC_SECRET: &str = "RIXSCLIENT_IPC_SECRET";

/// Mensagens que o jogo manda.
#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
#[serde(tag = "type", rename_all = "camelCase")]
pub enum ClientMessage {
    #[serde(rename_all = "camelCase")]
    Hello {
        v: u32,
        secret: String,
        client_version: String,
        minecraft_version: String,
    },
    Status {
        v: u32,
        /// `menu`, `singleplayer` ou `server`.
        state: String,
        #[serde(default)]
        server: Option<String>,
    },
}

/// Resposta do launcher ao `hello` certo.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Welcome {
    v: u32,
    #[serde(rename = "type")]
    kind: &'static str,
    launcher_version: String,
    locale: String,
}

/// Estado do jogo como a interface mostra.
#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct GameStatus {
    pub state: String,
    pub server: Option<String>,
    pub client_version: Option<String>,
}

/// Servidor IPC de uma execução do jogo.
pub struct IpcServer {
    /// Valor para `RIXSCLIENT_IPC_PATH`.
    pub path: String,
    /// Valor para `RIXSCLIENT_IPC_SECRET` (nunca vai para logs).
    pub secret: String,
    pub statuses: mpsc::Receiver<GameStatus>,
}

/// Compara sem vazar o tempo (o segredo não pode ser adivinhado por tentativa).
fn same_secret(a: &str, b: &str) -> bool {
    a.len() == b.len()
        && a.bytes()
            .zip(b.bytes())
            .fold(0u8, |acc, (x, y)| acc | (x ^ y))
            == 0
}

/// Abre o servidor e aceita uma única conexão autenticada.
///
/// # Errors
/// Se não der para abrir a porta local.
pub async fn start(launcher_version: &str, locale: &str) -> std::io::Result<IpcServer> {
    let listener = TcpListener::bind(("127.0.0.1", 0)).await?;
    let port = listener.local_addr()?.port();
    let mut bytes = [0u8; 32];
    getrandom::fill(&mut bytes).map_err(|e| std::io::Error::other(e.to_string()))?;
    let secret = hex::encode(bytes);
    let (tx, rx) = mpsc::channel(32);
    let expected = secret.clone();
    let welcome = Welcome {
        v: PROTOCOL_VERSION,
        kind: "welcome",
        launcher_version: launcher_version.to_owned(),
        locale: locale.to_owned(),
    };
    tokio::spawn(async move {
        // Tenta algumas conexões (uma errada não derruba o servidor); a primeira certa vence.
        for _ in 0..5 {
            let Ok(Ok((stream, peer))) =
                tokio::time::timeout(Duration::from_secs(600), listener.accept()).await
            else {
                return;
            };
            if !peer.ip().is_loopback() {
                continue;
            }
            let (read, mut write) = stream.into_split();
            let mut lines = BufReader::new(read).lines();
            let Ok(Ok(Some(first))) =
                tokio::time::timeout(Duration::from_secs(10), lines.next_line()).await
            else {
                continue;
            };
            let client_version = match serde_json::from_str::<ClientMessage>(&first) {
                Ok(ClientMessage::Hello {
                    v,
                    secret,
                    client_version,
                    ..
                }) if v == PROTOCOL_VERSION && same_secret(&secret, &expected) => client_version,
                _ => {
                    tracing::warn!("conexão IPC recusada (segredo ou versão inválidos)");
                    continue;
                }
            };
            let Ok(mut reply) = serde_json::to_string(&welcome) else {
                return;
            };
            reply.push('\n');
            if write.write_all(reply.as_bytes()).await.is_err() {
                return;
            }
            while let Ok(Some(line)) = lines.next_line().await {
                if line.len() > 64 * 1024 {
                    break;
                }
                if let Ok(ClientMessage::Status { state, server, .. }) = serde_json::from_str(&line)
                {
                    let status = GameStatus {
                        state,
                        server,
                        client_version: Some(client_version.clone()),
                    };
                    if tx.send(status).await.is_err() {
                        return;
                    }
                }
            }
            return;
        }
    });
    Ok(IpcServer {
        path: format!("tcp://127.0.0.1:{port}"),
        secret,
        statuses: rx,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use tokio::io::AsyncReadExt;
    use tokio::net::TcpStream;

    #[test]
    fn protocol_version_matches_shared_schema() {
        let schema: serde_json::Value =
            serde_json::from_str(include_str!("../../../shared/ipc-schema/ipc.schema.json"))
                .expect("esquema IPC é JSON válido");
        assert_eq!(
            schema["x-protocolVersion"].as_u64(),
            Some(u64::from(PROTOCOL_VERSION))
        );
    }

    #[test]
    fn constant_time_compare() {
        assert!(same_secret("abc", "abc"));
        assert!(!same_secret("abc", "abd"));
        assert!(!same_secret("abc", "ab"));
    }

    fn port(path: &str) -> u16 {
        path.rsplit(':').next().unwrap().parse().unwrap()
    }

    #[tokio::test]
    async fn rejects_wrong_secret_and_accepts_right_one() {
        let mut ipc = start("0.1.0", "pt-BR").await.unwrap();
        assert_eq!(ipc.secret.len(), 64);
        let p = port(&ipc.path);
        // Errado: o servidor fecha a conexão sem responder.
        let mut bad = TcpStream::connect(("127.0.0.1", p)).await.unwrap();
        bad.write_all(br#"{"type":"hello","v":1,"secret":"errado","clientVersion":"x","minecraftVersion":"1.8.9"}
"#).await.unwrap();
        let mut buf = Vec::new();
        let n = tokio::time::timeout(Duration::from_secs(2), bad.read_to_end(&mut buf))
            .await
            .unwrap()
            .unwrap();
        assert_eq!(n, 0);
        // Certo: recebe welcome e o launcher recebe o status.
        let mut good = TcpStream::connect(("127.0.0.1", p)).await.unwrap();
        let hello = format!(
            r#"{{"type":"hello","v":1,"secret":"{}","clientVersion":"0.1.0","minecraftVersion":"1.8.9"}}
"#,
            ipc.secret
        );
        good.write_all(hello.as_bytes()).await.unwrap();
        let mut reader = BufReader::new(&mut good);
        let mut line = String::new();
        reader.read_line(&mut line).await.unwrap();
        assert!(
            line.contains(r#""type":"welcome""#) && line.contains("pt-BR"),
            "{line}"
        );
        good.write_all(
            br#"{"type":"status","v":1,"state":"server","server":"mc.exemplo.com"}
"#,
        )
        .await
        .unwrap();
        let status = tokio::time::timeout(Duration::from_secs(2), ipc.statuses.recv())
            .await
            .unwrap()
            .unwrap();
        assert_eq!(status.state, "server");
        assert_eq!(status.server.as_deref(), Some("mc.exemplo.com"));
        assert_eq!(status.client_version.as_deref(), Some("0.1.0"));
    }
}
