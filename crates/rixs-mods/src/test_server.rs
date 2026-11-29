//! Servidor HTTP mínimo para os testes deste crate (rotas fixas, GET e POST).
#![allow(dead_code)] // Partes usadas pelos testes de conteúdo (resto da Fase 4).

use std::collections::HashMap;
use std::sync::{Arc, Mutex};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpListener;

#[derive(Clone)]
pub struct Route {
    pub method: &'static str,
    /// Caminho, com ou sem `?consulta` (sem consulta, aceita qualquer consulta).
    pub path: String,
    pub status: u16,
    pub body: Vec<u8>,
    pub content_type: &'static str,
}

impl Route {
    pub fn get(path: &str, status: u16, body: &str) -> Self {
        Self {
            method: "GET",
            path: path.into(),
            status,
            body: body.as_bytes().to_vec(),
            content_type: "application/json",
        }
    }
    pub fn post(path: &str, status: u16, body: &str) -> Self {
        Self {
            method: "POST",
            path: path.into(),
            status,
            body: body.as_bytes().to_vec(),
            content_type: "application/json",
        }
    }
    pub fn file(path: &str, body: Vec<u8>) -> Self {
        Self {
            method: "GET",
            path: path.into(),
            status: 200,
            body,
            content_type: "application/octet-stream",
        }
    }
}

pub struct TestServer {
    pub base: String,
    hits: Arc<Mutex<HashMap<String, usize>>>,
    /// Corpos recebidos em POST, por caminho.
    pub bodies: Arc<Mutex<HashMap<String, Vec<String>>>>,
}

impl TestServer {
    pub fn hits(&self, path: &str) -> usize {
        self.hits.lock().unwrap().get(path).copied().unwrap_or(0)
    }
}

pub async fn serve(routes: Vec<Route>) -> TestServer {
    let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
    let base = format!("http://{}", listener.local_addr().unwrap());
    let hits: Arc<Mutex<HashMap<String, usize>>> = Arc::default();
    let bodies: Arc<Mutex<HashMap<String, Vec<String>>>> = Arc::default();
    let (h, b) = (hits.clone(), bodies.clone());
    let routes = Arc::new(routes);
    tokio::spawn(async move {
        while let Ok((mut stream, _)) = listener.accept().await {
            let (routes, h, b) = (routes.clone(), h.clone(), b.clone());
            tokio::spawn(async move {
                let mut buf = Vec::new();
                let mut chunk = [0u8; 8192];
                let head_end = loop {
                    let Ok(n) = stream.read(&mut chunk).await else {
                        return;
                    };
                    if n == 0 {
                        return;
                    }
                    buf.extend_from_slice(&chunk[..n]);
                    if let Some(i) = buf.windows(4).position(|w| w == b"\r\n\r\n") {
                        break i + 4;
                    }
                };
                let head = String::from_utf8_lossy(&buf[..head_end]).into_owned();
                let mut first = head.lines().next().unwrap_or("").split_whitespace();
                let method = first.next().unwrap_or("").to_owned();
                let target = first.next().unwrap_or("/").to_owned();
                let len: usize = head
                    .lines()
                    .filter_map(|l| l.split_once(':'))
                    .find(|(k, _)| k.eq_ignore_ascii_case("content-length"))
                    .and_then(|(_, v)| v.trim().parse().ok())
                    .unwrap_or(0);
                while buf.len() < head_end + len {
                    let Ok(n) = stream.read(&mut chunk).await else {
                        return;
                    };
                    if n == 0 {
                        break;
                    }
                    buf.extend_from_slice(&chunk[..n]);
                }
                let path = target.split('?').next().unwrap_or("").to_owned();
                *h.lock().unwrap().entry(path.clone()).or_insert(0) += 1;
                if method == "POST" {
                    b.lock()
                        .unwrap()
                        .entry(path.clone())
                        .or_default()
                        .push(String::from_utf8_lossy(&buf[head_end..]).into_owned());
                }
                let route = routes
                    .iter()
                    .find(|r| r.method == method && (r.path == target || r.path == path));
                let (status, body, ct) = route.map_or((404, Vec::new(), "text/plain"), |r| {
                    (r.status, r.body.clone(), r.content_type)
                });
                let header = format!(
                    "HTTP/1.1 {status} X\r\ncontent-type: {ct}\r\ncontent-length: {}\r\nconnection: close\r\n\r\n",
                    body.len()
                );
                let _ = stream.write_all(header.as_bytes()).await;
                let _ = stream.write_all(&body).await;
                let _ = stream.shutdown().await;
            });
        }
    });
    TestServer { base, hits, bodies }
}
