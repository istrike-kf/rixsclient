//! PKCE (RFC 7636) e o servidor local em loopback que recebe o retorno do navegador.
//!
//! O servidor escuta só em `127.0.0.1`, numa porta escolhida pelo sistema, aceita uma única
//! resposta com o `state` certo e responde com uma página simples no idioma do usuário.

use crate::error::AuthError;
use crate::i18n::{Locale, t};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use sha2::{Digest, Sha256};
use std::fmt;
use std::time::Duration;
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpListener, TcpStream};

/// Bytes aleatórios seguros em base64url (sem `=`).
///
/// # Panics
/// Só se o sistema não tiver fonte de aleatoriedade.
#[must_use]
pub fn random_token(bytes: usize) -> String {
    let mut buf = vec![0u8; bytes];
    getrandom::fill(&mut buf).expect("aleatoriedade do sistema");
    URL_SAFE_NO_PAD.encode(buf)
}

/// Par PKCE: o `verifier` fica no launcher, o `challenge` vai para a Microsoft.
#[derive(Clone, PartialEq, Eq)]
pub struct Pkce {
    pub verifier: String,
    pub challenge: String,
}

impl fmt::Debug for Pkce {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("Pkce")
            .field("verifier", &"<oculto>")
            .field("challenge", &self.challenge)
            .finish()
    }
}

impl Pkce {
    /// Gera um par novo (método `S256`, verifier de 43 caracteres).
    #[must_use]
    pub fn generate() -> Self {
        Self::from_verifier(random_token(32))
    }

    /// Monta o par a partir de um verifier conhecido.
    #[must_use]
    pub fn from_verifier(verifier: String) -> Self {
        let challenge = challenge_for(&verifier);
        Self {
            verifier,
            challenge,
        }
    }
}

/// `BASE64URL(SHA256(verifier))`.
#[must_use]
pub fn challenge_for(verifier: &str) -> String {
    URL_SAFE_NO_PAD.encode(Sha256::digest(verifier.as_bytes()))
}

/// Servidor local que espera o retorno do login.
pub struct LoopbackServer {
    listener: TcpListener,
    port: u16,
}

/// O que chegou do navegador.
#[derive(Debug, Clone, PartialEq, Eq)]
enum Callback {
    Code(String),
    Denied,
    Ignored,
}

const MAX_REQUEST: usize = 16 * 1024;

impl LoopbackServer {
    /// Abre a porta (aleatória) em `127.0.0.1`.
    ///
    /// # Errors
    /// [`AuthError::Loopback`] se não der para abrir a porta.
    pub async fn bind() -> Result<Self, AuthError> {
        let listener = TcpListener::bind(("127.0.0.1", 0))
            .await
            .map_err(AuthError::Loopback)?;
        let port = listener.local_addr().map_err(AuthError::Loopback)?.port();
        Ok(Self { listener, port })
    }

    /// Endereço de retorno registrado no pedido (`http://127.0.0.1:<porta>`).
    #[must_use]
    pub fn redirect_uri(&self) -> String {
        format!("http://127.0.0.1:{}", self.port)
    }

    /// Espera o navegador voltar com o código de autorização.
    ///
    /// # Errors
    /// [`AuthError::Timeout`], [`AuthError::Cancelled`] (o usuário recusou) ou
    /// [`AuthError::Loopback`].
    pub async fn wait_for_code(
        self,
        expected_state: &str,
        timeout: Duration,
        locale: Locale,
    ) -> Result<String, AuthError> {
        let wait = async {
            loop {
                let (stream, _) = self.listener.accept().await.map_err(AuthError::Loopback)?;
                match handle(stream, expected_state, locale).await {
                    Ok(Callback::Code(code)) => return Ok(code),
                    Ok(Callback::Denied) => return Err(AuthError::Cancelled),
                    Ok(Callback::Ignored) => {}
                    Err(e) => tracing::debug!("pedido local ignorado: {e}"),
                }
            }
        };
        tokio::time::timeout(timeout, wait)
            .await
            .map_err(|_| AuthError::Timeout)?
    }
}

async fn handle(
    mut stream: TcpStream,
    expected_state: &str,
    locale: Locale,
) -> std::io::Result<Callback> {
    let mut buf = Vec::with_capacity(1024);
    let mut chunk = [0u8; 2048];
    while !buf.windows(4).any(|w| w == b"\r\n\r\n") {
        let n = tokio::time::timeout(Duration::from_secs(10), stream.read(&mut chunk))
            .await
            .map_err(|_| std::io::Error::other("tempo esgotado"))??;
        if n == 0 || buf.len() + n > MAX_REQUEST {
            return Ok(Callback::Ignored);
        }
        buf.extend_from_slice(&chunk[..n]);
    }
    let head = String::from_utf8_lossy(&buf);
    let target = head
        .lines()
        .next()
        .and_then(|line| line.strip_prefix("GET "))
        .and_then(|rest| rest.split(' ').next())
        .unwrap_or("");
    let callback = parse_callback(target, expected_state);
    let (status, ok) = match &callback {
        Callback::Code(_) => ("200 OK", true),
        Callback::Denied => ("200 OK", false),
        Callback::Ignored => ("404 Not Found", false),
    };
    let body = if callback == Callback::Ignored {
        String::new()
    } else {
        page(locale, ok)
    };
    let response = format!(
        "HTTP/1.1 {status}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n{body}",
        body.len()
    );
    stream.write_all(response.as_bytes()).await?;
    stream.shutdown().await?;
    Ok(callback)
}

fn parse_callback(target: &str, expected_state: &str) -> Callback {
    let Ok(url) = url::Url::parse(&format!("http://127.0.0.1{target}")) else {
        return Callback::Ignored;
    };
    if url.path() != "/" {
        return Callback::Ignored;
    }
    let mut code = None;
    let mut state = None;
    let mut error = None;
    for (k, v) in url.query_pairs() {
        match k.as_ref() {
            "code" => code = Some(v.into_owned()),
            "state" => state = Some(v.into_owned()),
            "error" => error = Some(v.into_owned()),
            _ => {}
        }
    }
    // Só aceita respostas com o `state` deste pedido (proteção contra CSRF).
    if state.as_deref() != Some(expected_state) {
        return Callback::Ignored;
    }
    match (code, error) {
        (Some(c), None) if !c.is_empty() => Callback::Code(c),
        (_, Some(_)) => Callback::Denied,
        _ => Callback::Ignored,
    }
}

fn page(locale: Locale, ok: bool) -> String {
    let (title, body) = if ok {
        ("auth.browser.doneTitle", "auth.browser.doneBody")
    } else {
        ("auth.browser.failTitle", "auth.browser.failBody")
    };
    let title = html_escape(&t(locale, title, &[]));
    let body = html_escape(&t(locale, body, &[]));
    format!(
        "<!doctype html><html lang=\"{}\"><head><meta charset=\"utf-8\"><title>{title}</title>\
<style>body{{font-family:system-ui,sans-serif;background:#0d0d12;color:#f2f2f5;display:grid;place-items:center;height:100vh;margin:0}}\
main{{text-align:center;max-width:28rem;padding:1rem}}</style></head>\
<body><main><h1>{title}</h1><p>{body}</p></main></body></html>",
        locale.tag()
    )
}

fn html_escape(s: &str) -> String {
    s.replace('&', "&amp;")
        .replace('<', "&lt;")
        .replace('>', "&gt;")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rfc7636_example() {
        // Exemplo do apêndice B da RFC 7636.
        assert_eq!(
            challenge_for("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        );
        let p = Pkce::generate();
        assert_eq!(p.verifier.len(), 43);
        assert_ne!(Pkce::generate().verifier, p.verifier);
        assert!(!format!("{p:?}").contains(&p.verifier));
    }

    #[test]
    fn parses_callbacks() {
        assert_eq!(
            parse_callback("/?code=abc&state=s1", "s1"),
            Callback::Code("abc".into())
        );
        assert_eq!(
            parse_callback("/?code=abc&state=xx", "s1"),
            Callback::Ignored
        );
        assert_eq!(parse_callback("/?code=abc", "s1"), Callback::Ignored);
        assert_eq!(
            parse_callback("/?error=access_denied&state=s1", "s1"),
            Callback::Denied
        );
        assert_eq!(parse_callback("/favicon.ico", "s1"), Callback::Ignored);
    }

    #[tokio::test]
    async fn server_receives_code_and_ignores_noise() {
        let server = LoopbackServer::bind().await.unwrap();
        let uri = server.redirect_uri();
        assert!(uri.starts_with("http://127.0.0.1:"));
        let browser = tokio::spawn(async move {
            let http = reqwest::Client::new();
            let r = http.get(format!("{uri}/favicon.ico")).send().await.unwrap();
            assert_eq!(r.status(), 404);
            let r = http
                .get(format!("{uri}/?code=x&state=errado"))
                .send()
                .await
                .unwrap();
            assert_eq!(r.status(), 404);
            let r = http
                .get(format!("{uri}/?code=codigo-123&state=certo"))
                .send()
                .await
                .unwrap();
            r.text().await.unwrap()
        });
        let code = server
            .wait_for_code("certo", Duration::from_secs(10), Locale::PtBr)
            .await
            .unwrap();
        assert_eq!(code, "codigo-123");
        assert!(browser.await.unwrap().contains("Login concluído"));
    }

    #[tokio::test]
    async fn server_times_out_and_reports_denial() {
        let server = LoopbackServer::bind().await.unwrap();
        let r = server
            .wait_for_code("s", Duration::from_millis(50), Locale::EnUs)
            .await;
        assert!(matches!(r, Err(AuthError::Timeout)));

        let server = LoopbackServer::bind().await.unwrap();
        let uri = server.redirect_uri();
        tokio::spawn(async move {
            let _ = reqwest::get(format!("{uri}/?error=access_denied&state=s")).await;
        });
        let r = server
            .wait_for_code("s", Duration::from_secs(10), Locale::EnUs)
            .await;
        assert!(matches!(r, Err(AuthError::Cancelled)));
    }
}
