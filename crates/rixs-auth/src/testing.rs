//! Servidor falso da Microsoft, Xbox Live e Minecraft, para testes e para desenvolver a
//! interface sem client ID. Só existe com a feature `testing` (ou nos testes).
//!
//! Nunca é usado em produção: as URLs padrão apontam para os serviços reais.

use crate::config::Endpoints;
use crate::pkce::challenge_for;
use std::collections::HashMap;
use std::sync::{Arc, Mutex};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpListener, TcpStream};

/// Refresh token aceito pelo servidor falso.
pub const VALID_REFRESH: &str = "refresh-valido";
/// Token do Minecraft devolvido pelo servidor falso.
pub const MC_TOKEN: &str = "mc-token-falso";

/// Como o servidor falso deve se comportar.
#[derive(Debug, Clone)]
pub struct Scenario {
    /// Erro XSTS a devolver (`XErr`), ou `None` para sucesso.
    pub xsts_error: Option<u64>,
    /// A conta tem o Minecraft?
    pub owns_game: bool,
    /// A Mojang liberou o client ID?
    pub approved: bool,
    /// Quantas vezes o device code responde "authorization_pending" antes de liberar.
    pub pending_polls: usize,
    pub player_name: String,
    /// UUID sem hífens.
    pub player_id: String,
}

impl Default for Scenario {
    fn default() -> Self {
        Self {
            xsts_error: None,
            owns_game: true,
            approved: true,
            pending_polls: 1,
            player_name: "JogadorTeste".into(),
            player_id: "de04255c6f033dd2a1c5f87c5629ba10".into(),
        }
    }
}

#[derive(Default)]
struct State {
    hits: HashMap<String, usize>,
    polls: usize,
    challenges: HashMap<String, String>,
}

/// Servidor rodando em `127.0.0.1` numa porta aleatória.
pub struct FakeMicrosoft {
    base: String,
    state: Arc<Mutex<State>>,
}

impl FakeMicrosoft {
    /// Sobe o servidor.
    ///
    /// # Panics
    /// Se não conseguir abrir uma porta local.
    pub async fn start(scenario: Scenario) -> Self {
        let listener = TcpListener::bind("127.0.0.1:0").await.expect("porta local");
        let base = format!("http://{}", listener.local_addr().expect("endereço"));
        let state: Arc<Mutex<State>> = Arc::default();
        let st = state.clone();
        let scenario = Arc::new(scenario);
        tokio::spawn(async move {
            while let Ok((stream, _)) = listener.accept().await {
                let st = st.clone();
                let sc = scenario.clone();
                tokio::spawn(async move {
                    let _ = serve(stream, &st, &sc).await;
                });
            }
        });
        Self { base, state }
    }

    /// Endereços para usar no [`crate::config::MsaConfig`].
    #[must_use]
    pub fn endpoints(&self) -> Endpoints {
        Endpoints {
            oauth: format!("{}/oauth", self.base),
            xbox_user: format!("{}/xbox", self.base),
            xsts: format!("{}/xsts", self.base),
            minecraft: format!("{}/mc", self.base),
        }
    }

    /// Quantas vezes um caminho foi chamado.
    ///
    /// # Panics
    /// Se o estado interno estiver envenenado.
    #[must_use]
    pub fn hits(&self, path: &str) -> usize {
        self.state
            .lock()
            .expect("estado")
            .hits
            .get(path)
            .copied()
            .unwrap_or(0)
    }
}

struct Request {
    method: String,
    path: String,
    query: HashMap<String, String>,
    form: HashMap<String, String>,
}

async fn read_request(stream: &mut TcpStream) -> std::io::Result<Request> {
    let mut buf = Vec::new();
    let mut chunk = [0u8; 4096];
    let header_end = loop {
        let n = stream.read(&mut chunk).await?;
        if n == 0 {
            return Err(std::io::Error::other("conexão fechada"));
        }
        buf.extend_from_slice(&chunk[..n]);
        if let Some(i) = buf.windows(4).position(|w| w == b"\r\n\r\n") {
            break i + 4;
        }
    };
    let head = String::from_utf8_lossy(&buf[..header_end]).into_owned();
    let mut lines = head.lines();
    let mut first = lines.next().unwrap_or("").split_whitespace();
    let method = first.next().unwrap_or("").to_owned();
    let target = first.next().unwrap_or("/").to_owned();
    let length: usize = lines
        .filter_map(|l| l.split_once(':'))
        .find(|(k, _)| k.eq_ignore_ascii_case("content-length"))
        .and_then(|(_, v)| v.trim().parse().ok())
        .unwrap_or(0);
    while buf.len() < header_end + length {
        let n = stream.read(&mut chunk).await?;
        if n == 0 {
            break;
        }
        buf.extend_from_slice(&chunk[..n]);
    }
    let body = String::from_utf8_lossy(&buf[header_end..]).into_owned();
    let url = url::Url::parse(&format!("http://x{target}")).map_err(std::io::Error::other)?;
    let query = url.query_pairs().into_owned().collect();
    let form = url::form_urlencoded::parse(body.as_bytes())
        .into_owned()
        .collect();
    Ok(Request {
        method,
        path: url.path().to_owned(),
        query,
        form,
    })
}

async fn respond(
    stream: &mut TcpStream,
    status: &str,
    extra: &str,
    body: &str,
) -> std::io::Result<()> {
    let r = format!(
        "HTTP/1.1 {status}\r\nContent-Type: application/json\r\nContent-Length: {}\r\n{extra}Connection: close\r\n\r\n{body}",
        body.len()
    );
    stream.write_all(r.as_bytes()).await?;
    stream.shutdown().await
}

fn tokens_json() -> String {
    format!(
        r#"{{"access_token":"ms-access-falso","refresh_token":"{VALID_REFRESH}","expires_in":3600}}"#
    )
}

async fn serve(mut stream: TcpStream, state: &Mutex<State>, sc: &Scenario) -> std::io::Result<()> {
    let req = read_request(&mut stream).await?;
    {
        let mut s = state.lock().map_err(|_| std::io::Error::other("estado"))?;
        *s.hits.entry(req.path.clone()).or_insert(0) += 1;
    }
    let form = |k: &str| req.form.get(k).cloned().unwrap_or_default();
    match (req.method.as_str(), req.path.as_str()) {
        ("GET", "/oauth/authorize") => {
            let state_param = req.query.get("state").cloned().unwrap_or_default();
            let redirect = req.query.get("redirect_uri").cloned().unwrap_or_default();
            let challenge = req.query.get("code_challenge").cloned().unwrap_or_default();
            state
                .lock()
                .map_err(|_| std::io::Error::other("estado"))?
                .challenges
                .insert("codigo-bom".into(), challenge);
            let location = format!("{redirect}/?code=codigo-bom&state={state_param}");
            respond(&mut stream, "302 Found", &format!("Location: {location}\r\n"), "").await
        }
        ("POST", "/oauth/devicecode") => {
            let body = r#"{"device_code":"device-falso","user_code":"RIXS-1234","verification_uri":"https://www.microsoft.com/link","expires_in":60,"interval":0}"#;
            respond(&mut stream, "200 OK", "", body).await
        }
        ("POST", "/oauth/token") => match form("grant_type").as_str() {
            "refresh_token" if form("refresh_token") == VALID_REFRESH => {
                respond(&mut stream, "200 OK", "", &tokens_json()).await
            }
            "refresh_token" => respond(&mut stream, "400 Bad Request", "", r#"{"error":"invalid_grant"}"#).await,
            "authorization_code" => {
                let expected = state
                    .lock()
                    .map_err(|_| std::io::Error::other("estado"))?
                    .challenges
                    .get(&form("code"))
                    .cloned();
                if expected.as_deref() == Some(challenge_for(&form("code_verifier")).as_str()) {
                    respond(&mut stream, "200 OK", "", &tokens_json()).await
                } else {
                    respond(&mut stream, "400 Bad Request", "", r#"{"error":"invalid_grant"}"#).await
                }
            }
            "urn:ietf:params:oauth:grant-type:device_code" => {
                let polls = {
                    let mut s = state.lock().map_err(|_| std::io::Error::other("estado"))?;
                    s.polls += 1;
                    s.polls
                };
                if polls <= sc.pending_polls {
                    respond(&mut stream, "400 Bad Request", "", r#"{"error":"authorization_pending"}"#).await
                } else {
                    respond(&mut stream, "200 OK", "", &tokens_json()).await
                }
            }
            _ => respond(&mut stream, "400 Bad Request", "", r#"{"error":"unsupported_grant_type"}"#).await,
        },
        ("POST", "/xbox/user/authenticate") => {
            respond(&mut stream, "200 OK", "", r#"{"Token":"xbl-falso","DisplayClaims":{"xui":[{"uhs":"uhs123"}]}}"#).await
        }
        ("POST", "/xsts/xsts/authorize") => match sc.xsts_error {
            Some(code) => {
                let body = format!(r#"{{"Identity":"0","XErr":{code},"Message":"","Redirect":"https://start.ui.xboxlive.com/CreateAccount"}}"#);
                respond(&mut stream, "401 Unauthorized", "", &body).await
            }
            None => respond(&mut stream, "200 OK", "", r#"{"Token":"xsts-falso","DisplayClaims":{"xui":[{"uhs":"uhs123"}]}}"#).await,
        },
        ("POST", "/mc/authentication/login_with_xbox") if !sc.approved => {
            respond(&mut stream, "403 Forbidden", "", r#"{"path":"/authentication/login_with_xbox","errorMessage":"Invalid app registration"}"#).await
        }
        ("POST", "/mc/authentication/login_with_xbox") => {
            let body = format!(r#"{{"username":"x","access_token":"{MC_TOKEN}","token_type":"Bearer","expires_in":86400}}"#);
            respond(&mut stream, "200 OK", "", &body).await
        }
        ("GET", "/mc/entitlements/mcstore") => {
            let body = if sc.owns_game {
                r#"{"items":[{"name":"product_minecraft"},{"name":"game_minecraft"}]}"#
            } else {
                r#"{"items":[]}"#
            };
            respond(&mut stream, "200 OK", "", body).await
        }
        ("GET", "/mc/minecraft/profile") => {
            let body = format!(r#"{{"id":"{}","name":"{}","skins":[],"capes":[]}}"#, sc.player_id, sc.player_name);
            respond(&mut stream, "200 OK", "", &body).await
        }
        _ => respond(&mut stream, "404 Not Found", "", "{}").await,
    }
}
