//! Motor de download: vários arquivos ao mesmo tempo, retentativas com espera crescente,
//! continuação de onde parou (HTTP Range), verificação de SHA-1 e gravação atômica
//! (`arquivo.part` → `arquivo`).

use futures_util::StreamExt;
use sha1::{Digest, Sha1};
use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, AtomicU64, AtomicUsize, Ordering};
use std::time::Duration;
use tokio::io::{AsyncReadExt, AsyncWriteExt};

/// Um arquivo para baixar.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DownloadTask {
    pub url: String,
    pub dest: PathBuf,
    /// SHA-1 esperado (minúsculo). Sem ele, só o tamanho é conferido (se houver).
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

/// Como conferir arquivos que já existem no disco.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum VerifyMode {
    /// Arquivo existente com o tamanho certo é aceito sem recalcular o hash (rápido).
    #[default]
    Fast,
    /// Recalcula o hash de tudo ("Verificar e reparar arquivos").
    Full,
}

/// Progresso agregado, seguro para ler de outra thread.
#[derive(Debug, Default)]
pub struct Progress {
    pub total_files: AtomicUsize,
    pub done_files: AtomicUsize,
    pub total_bytes: AtomicU64,
    pub downloaded_bytes: AtomicU64,
}

impl Progress {
    /// Fotografia do progresso: (arquivos prontos, total de arquivos, bytes baixados, total de bytes).
    #[must_use]
    pub fn snapshot(&self) -> (usize, usize, u64, u64) {
        (
            self.done_files.load(Ordering::Relaxed),
            self.total_files.load(Ordering::Relaxed),
            self.downloaded_bytes.load(Ordering::Relaxed),
            self.total_bytes.load(Ordering::Relaxed),
        )
    }
}

/// Opções do motor.
#[derive(Debug, Clone)]
pub struct DownloadOptions {
    /// Downloads ao mesmo tempo (1 a 64; padrão 16).
    pub concurrency: usize,
    /// Tentativas extras depois da primeira.
    pub retries: u32,
    /// Espera base entre tentativas (dobra a cada tentativa, com variação aleatória).
    pub backoff: Duration,
    pub verify: VerifyMode,
    pub progress: Arc<Progress>,
    pub cancel: Arc<AtomicBool>,
}

impl Default for DownloadOptions {
    fn default() -> Self {
        Self {
            concurrency: 16,
            retries: 4,
            backoff: Duration::from_millis(500),
            verify: VerifyMode::Fast,
            progress: Arc::default(),
            cancel: Arc::default(),
        }
    }
}

#[derive(Debug, thiserror::Error)]
pub enum DownloadError {
    #[error("download cancelado")]
    Cancelled,
    #[error("falha ao baixar {url}: {message}")]
    Failed { url: String, message: String },
    #[error("arquivo corrompido em {url}: SHA-1 esperado {expected}, recebido {actual}")]
    HashMismatch {
        url: String,
        expected: String,
        actual: String,
    },
    #[error("erro de disco em {path}: {source}")]
    Io {
        path: PathBuf,
        #[source]
        source: std::io::Error,
    },
}

impl DownloadError {
    fn retryable(&self) -> bool {
        matches!(self, Self::Failed { .. } | Self::HashMismatch { .. })
    }
}

/// Resultado de um lote.
#[derive(Debug, Default, Clone, PartialEq, Eq)]
pub struct DownloadSummary {
    pub downloaded: usize,
    pub already_ok: usize,
}

fn io_err(path: &Path) -> impl FnOnce(std::io::Error) -> DownloadError + '_ {
    move |source| DownloadError::Io {
        path: path.to_path_buf(),
        source,
    }
}

fn part_path(dest: &Path) -> PathBuf {
    let mut name = dest.file_name().unwrap_or_default().to_os_string();
    name.push(".part");
    dest.with_file_name(name)
}

/// O arquivo já está no disco e correto?
async fn already_ok(task: &DownloadTask, verify: VerifyMode) -> bool {
    let Ok(meta) = tokio::fs::metadata(&task.dest).await else {
        return false;
    };
    if let Some(size) = task.size
        && meta.len() != size
    {
        return false;
    }
    // Sem tamanho conhecido, ou no modo completo, o hash é a única garantia.
    let must_hash = verify == VerifyMode::Full || task.size.is_none();
    match &task.sha1 {
        Some(expected) if must_hash => {
            let dest = task.dest.clone();
            let expected = expected.clone();
            tokio::task::spawn_blocking(move || {
                crate::fsutil::sha1_file(&dest).is_ok_and(|h| h.eq_ignore_ascii_case(&expected))
            })
            .await
            .unwrap_or(false)
        }
        _ => true,
    }
}

async fn download_once(
    client: &reqwest::Client,
    task: &DownloadTask,
    options: &DownloadOptions,
) -> Result<(), DownloadError> {
    let part = part_path(&task.dest);
    if let Some(parent) = task.dest.parent() {
        tokio::fs::create_dir_all(parent)
            .await
            .map_err(io_err(parent))?;
    }

    // Continua de onde parou, recalculando o hash do pedaço que já existe.
    let mut hasher = Sha1::new();
    let mut existing = 0u64;
    if let Ok(mut file) = tokio::fs::File::open(&part).await {
        let mut buf = vec![0u8; 64 * 1024];
        loop {
            let n = file.read(&mut buf).await.map_err(io_err(&part))?;
            if n == 0 {
                break;
            }
            hasher.update(&buf[..n]);
            existing += n as u64;
        }
    }
    if task.size.is_some_and(|s| existing >= s) {
        // Pedaço completo (ou maior que o esperado): recomeça do zero.
        existing = 0;
        hasher = Sha1::new();
    }

    let mut request = client.get(&task.url);
    if existing > 0 {
        request = request.header(reqwest::header::RANGE, format!("bytes={existing}-"));
    }
    let fail = |message: String| DownloadError::Failed {
        url: task.url.clone(),
        message,
    };
    let response = request.send().await.map_err(|e| fail(e.to_string()))?;
    let status = response.status();
    if !status.is_success() {
        return Err(fail(format!("HTTP {status}")));
    }
    let resumed = existing > 0 && status == reqwest::StatusCode::PARTIAL_CONTENT;
    if !resumed {
        existing = 0;
        hasher = Sha1::new();
    }

    let mut file = tokio::fs::OpenOptions::new()
        .create(true)
        .write(true)
        .append(resumed)
        .truncate(!resumed)
        .open(&part)
        .await
        .map_err(io_err(&part))?;

    let mut written = existing;
    let mut stream = response.bytes_stream();
    while let Some(chunk) = stream.next().await {
        if options.cancel.load(Ordering::Relaxed) {
            file.flush().await.map_err(io_err(&part))?;
            return Err(DownloadError::Cancelled);
        }
        let chunk = chunk.map_err(|e| fail(e.to_string()))?;
        hasher.update(&chunk);
        file.write_all(&chunk).await.map_err(io_err(&part))?;
        written += chunk.len() as u64;
        options
            .progress
            .downloaded_bytes
            .fetch_add(chunk.len() as u64, Ordering::Relaxed);
    }
    file.flush().await.map_err(io_err(&part))?;
    file.sync_all().await.map_err(io_err(&part))?;
    drop(file);

    if let Some(size) = task.size
        && written != size
    {
        let _ = tokio::fs::remove_file(&part).await;
        return Err(fail(format!(
            "tamanho errado: esperado {size}, recebido {written}"
        )));
    }
    let actual = hex::encode(hasher.finalize());
    if let Some(expected) = &task.sha1
        && !expected.eq_ignore_ascii_case(&actual)
    {
        let _ = tokio::fs::remove_file(&part).await;
        return Err(DownloadError::HashMismatch {
            url: task.url.clone(),
            expected: expected.clone(),
            actual,
        });
    }
    tokio::fs::rename(&part, &task.dest)
        .await
        .map_err(io_err(&task.dest))
}

async fn download_with_retries(
    client: &reqwest::Client,
    task: &DownloadTask,
    options: &DownloadOptions,
) -> Result<bool, DownloadError> {
    if already_ok(task, options.verify).await {
        return Ok(false);
    }
    let mut attempt = 0;
    loop {
        if options.cancel.load(Ordering::Relaxed) {
            return Err(DownloadError::Cancelled);
        }
        match download_once(client, task, options).await {
            Ok(()) => return Ok(true),
            Err(e) if e.retryable() && attempt < options.retries => {
                let base = options.backoff.saturating_mul(1 << attempt.min(10));
                let jitter = Duration::from_millis(fastrand::u64(0..=base.as_millis() as u64 / 2));
                tracing::warn!("tentando de novo ({}): {e}", attempt + 1);
                tokio::time::sleep(base + jitter).await;
                attempt += 1;
            }
            Err(e) => return Err(e),
        }
    }
}

/// Baixa todos os arquivos. Para no primeiro erro definitivo ou ao cancelar.
///
/// # Errors
/// [`DownloadError`] do primeiro arquivo que falhou de vez.
pub async fn download_all(
    client: &reqwest::Client,
    tasks: Vec<DownloadTask>,
    options: &DownloadOptions,
) -> Result<DownloadSummary, DownloadError> {
    let progress = &options.progress;
    progress
        .total_files
        .fetch_add(tasks.len(), Ordering::Relaxed);
    progress.total_bytes.fetch_add(
        tasks.iter().filter_map(|t| t.size).sum::<u64>(),
        Ordering::Relaxed,
    );
    let concurrency = options.concurrency.clamp(1, 64);
    let mut results = futures_util::stream::iter(tasks)
        .map(|task| async move {
            let r = download_with_retries(client, &task, options).await;
            if let Ok(false) = r {
                // Já existia: conta como baixado para a barra de progresso.
                options
                    .progress
                    .downloaded_bytes
                    .fetch_add(task.size.unwrap_or(0), Ordering::Relaxed);
            }
            options.progress.done_files.fetch_add(1, Ordering::Relaxed);
            r
        })
        .buffer_unordered(concurrency);

    let mut summary = DownloadSummary::default();
    while let Some(result) = results.next().await {
        match result {
            Ok(true) => summary.downloaded += 1,
            Ok(false) => summary.already_ok += 1,
            Err(e) => {
                options.cancel.store(true, Ordering::Relaxed);
                return Err(e);
            }
        }
    }
    Ok(summary)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashMap;
    use std::sync::Mutex;
    use tokio::io::{AsyncBufReadExt, AsyncWriteExt, BufReader};
    use tokio::net::TcpListener;

    /// Servidor HTTP mínimo para testes: rotas fixas, falhas programadas e suporte a Range.
    struct TestServer {
        base: String,
        hits: Arc<Mutex<HashMap<String, usize>>>,
    }

    #[derive(Clone)]
    struct Route {
        body: Vec<u8>,
        /// Quantas primeiras requisições respondem 500.
        fail_first: usize,
        /// Corta a resposta depois de N bytes na primeira requisição (simula queda).
        truncate_first: Option<usize>,
    }

    async fn serve(routes: HashMap<String, Route>) -> TestServer {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let base = format!("http://{}", listener.local_addr().unwrap());
        let hits: Arc<Mutex<HashMap<String, usize>>> = Arc::default();
        let hits2 = hits.clone();
        let routes = Arc::new(routes);
        tokio::spawn(async move {
            loop {
                let Ok((stream, _)) = listener.accept().await else {
                    break;
                };
                let routes = routes.clone();
                let hits = hits2.clone();
                tokio::spawn(async move {
                    let (read, mut write) = stream.into_split();
                    let mut reader = BufReader::new(read);
                    let mut line = String::new();
                    reader.read_line(&mut line).await.unwrap();
                    let path = line.split_whitespace().nth(1).unwrap_or("/").to_owned();
                    let mut range_start = 0usize;
                    loop {
                        let mut h = String::new();
                        reader.read_line(&mut h).await.unwrap();
                        if h == "\r\n" || h.is_empty() {
                            break;
                        }
                        if let Some(v) = h.to_ascii_lowercase().strip_prefix("range: bytes=") {
                            range_start = v.trim().trim_end_matches('-').parse().unwrap_or(0);
                        }
                    }
                    let n = {
                        let mut map = hits.lock().unwrap();
                        let e = map.entry(path.clone()).or_insert(0);
                        *e += 1;
                        *e
                    };
                    let Some(route) = routes.get(&path) else {
                        let _ = write.write_all(b"HTTP/1.1 404 Not Found\r\ncontent-length: 0\r\nconnection: close\r\n\r\n").await;
                        return;
                    };
                    if n <= route.fail_first {
                        let _ = write.write_all(b"HTTP/1.1 500 Internal Server Error\r\ncontent-length: 0\r\nconnection: close\r\n\r\n").await;
                        return;
                    }
                    let body = &route.body[range_start.min(route.body.len())..];
                    let status = if range_start > 0 {
                        "206 Partial Content"
                    } else {
                        "200 OK"
                    };
                    let header = format!(
                        "HTTP/1.1 {status}\r\ncontent-length: {}\r\nconnection: close\r\n\r\n",
                        body.len()
                    );
                    let _ = write.write_all(header.as_bytes()).await;
                    match route.truncate_first {
                        Some(cut) if n == route.fail_first + 1 => {
                            let _ = write.write_all(&body[..cut]).await;
                        }
                        _ => {
                            let _ = write.write_all(body).await;
                        }
                    }
                    let _ = write.shutdown().await;
                });
            }
        });
        TestServer { base, hits }
    }

    fn task(server: &TestServer, path: &str, dest: &Path, body: &[u8]) -> DownloadTask {
        DownloadTask {
            url: format!("{}{path}", server.base),
            dest: dest.to_path_buf(),
            sha1: Some(crate::fsutil::sha1_bytes(body)),
            size: Some(body.len() as u64),
        }
    }

    fn fast_options() -> DownloadOptions {
        DownloadOptions {
            backoff: Duration::from_millis(5),
            ..Default::default()
        }
    }

    fn body(n: usize) -> Vec<u8> {
        (0..n).map(|i| (i % 251) as u8).collect()
    }

    #[tokio::test]
    async fn downloads_many_files_in_parallel() {
        let mut routes = HashMap::new();
        for i in 0..40 {
            routes.insert(
                format!("/f{i}"),
                Route {
                    body: body(1000 + i),
                    fail_first: 0,
                    truncate_first: None,
                },
            );
        }
        let server = serve(routes).await;
        let dir = tempfile::tempdir().unwrap();
        let tasks: Vec<_> = (0..40)
            .map(|i| {
                task(
                    &server,
                    &format!("/f{i}"),
                    &dir.path().join(format!("sub/f{i}")),
                    &body(1000 + i),
                )
            })
            .collect();
        let opts = fast_options();
        let summary = download_all(&crate::http::client(), tasks.clone(), &opts)
            .await
            .unwrap();
        assert_eq!(summary.downloaded, 40);
        assert_eq!(opts.progress.snapshot().0, 40);
        assert_eq!(
            std::fs::read(dir.path().join("sub/f7")).unwrap(),
            body(1007)
        );
        // Segunda vez: nada é baixado de novo.
        let again = download_all(&crate::http::client(), tasks, &fast_options())
            .await
            .unwrap();
        assert_eq!(
            again,
            DownloadSummary {
                downloaded: 0,
                already_ok: 40
            }
        );
    }

    #[tokio::test]
    async fn retries_server_errors() {
        let b = body(5000);
        let server = serve(HashMap::from([(
            "/flaky".to_owned(),
            Route {
                body: b.clone(),
                fail_first: 2,
                truncate_first: None,
            },
        )]))
        .await;
        let dir = tempfile::tempdir().unwrap();
        let t = task(&server, "/flaky", &dir.path().join("flaky"), &b);
        download_all(&crate::http::client(), vec![t], &fast_options())
            .await
            .unwrap();
        assert_eq!(server.hits.lock().unwrap()["/flaky"], 3);
    }

    #[tokio::test]
    async fn rejects_wrong_hash_after_retries() {
        let b = body(100);
        let server = serve(HashMap::from([(
            "/bad".to_owned(),
            Route {
                body: b.clone(),
                fail_first: 0,
                truncate_first: None,
            },
        )]))
        .await;
        let dir = tempfile::tempdir().unwrap();
        let mut t = task(&server, "/bad", &dir.path().join("bad"), &b);
        t.sha1 = Some("0000000000000000000000000000000000000000".into());
        let err = download_all(&crate::http::client(), vec![t], &fast_options())
            .await
            .unwrap_err();
        assert!(matches!(err, DownloadError::HashMismatch { .. }), "{err}");
        assert!(!dir.path().join("bad").exists());
        assert!(!dir.path().join("bad.part").exists());
        assert_eq!(server.hits.lock().unwrap()["/bad"], 5);
    }

    #[tokio::test]
    async fn resumes_partial_download_with_range() {
        let b = body(20_000);
        let server = serve(HashMap::from([(
            "/big".to_owned(),
            Route {
                body: b.clone(),
                fail_first: 0,
                truncate_first: None,
            },
        )]))
        .await;
        let dir = tempfile::tempdir().unwrap();
        let dest = dir.path().join("big");
        // Simula um download anterior interrompido na metade.
        std::fs::write(part_path(&dest), &b[..12_345]).unwrap();
        let t = task(&server, "/big", &dest, &b);
        let opts = fast_options();
        download_all(&crate::http::client(), vec![t], &opts)
            .await
            .unwrap();
        assert_eq!(std::fs::read(&dest).unwrap(), b);
        // Só a parte que faltava foi transferida.
        assert_eq!(opts.progress.snapshot().2, (20_000 - 12_345) as u64);
    }

    #[tokio::test]
    async fn recovers_from_dropped_connection() {
        let b = body(10_000);
        let server = serve(HashMap::from([(
            "/drop".to_owned(),
            Route {
                body: b.clone(),
                fail_first: 0,
                truncate_first: Some(3000),
            },
        )]))
        .await;
        let dir = tempfile::tempdir().unwrap();
        let t = task(&server, "/drop", &dir.path().join("drop"), &b);
        download_all(&crate::http::client(), vec![t], &fast_options())
            .await
            .unwrap();
        assert_eq!(std::fs::read(dir.path().join("drop")).unwrap(), b);
    }

    #[tokio::test]
    async fn cancel_stops_everything() {
        let server = serve(HashMap::new()).await;
        let dir = tempfile::tempdir().unwrap();
        let opts = fast_options();
        opts.cancel.store(true, Ordering::Relaxed);
        let t = DownloadTask {
            url: format!("{}/x", server.base),
            dest: dir.path().join("x"),
            sha1: None,
            size: None,
        };
        let err = download_all(&crate::http::client(), vec![t], &opts)
            .await
            .unwrap_err();
        assert!(matches!(err, DownloadError::Cancelled));
    }

    #[tokio::test]
    async fn not_found_fails_cleanly() {
        let server = serve(HashMap::new()).await;
        let dir = tempfile::tempdir().unwrap();
        let t = DownloadTask {
            url: format!("{}/missing", server.base),
            dest: dir.path().join("m"),
            sha1: None,
            size: None,
        };
        let mut opts = fast_options();
        opts.retries = 1;
        let err = download_all(&crate::http::client(), vec![t], &opts)
            .await
            .unwrap_err();
        assert!(err.to_string().contains("404"), "{err}");
    }

    #[tokio::test]
    async fn full_verify_redownloads_corrupted_file() {
        let b = body(3000);
        let server = serve(HashMap::from([(
            "/c".to_owned(),
            Route {
                body: b.clone(),
                fail_first: 0,
                truncate_first: None,
            },
        )]))
        .await;
        let dir = tempfile::tempdir().unwrap();
        let dest = dir.path().join("c");
        let mut corrupted = b.clone();
        corrupted[10] ^= 0xFF;
        std::fs::write(&dest, &corrupted).unwrap();
        let t = task(&server, "/c", &dest, &b);
        // Modo rápido: tamanho igual, aceita.
        let fast = download_all(&crate::http::client(), vec![t.clone()], &fast_options())
            .await
            .unwrap();
        assert_eq!(fast.already_ok, 1);
        // Modo completo: percebe o arquivo corrompido e baixa de novo.
        let opts = DownloadOptions {
            verify: VerifyMode::Full,
            ..fast_options()
        };
        let full = download_all(&crate::http::client(), vec![t], &opts)
            .await
            .unwrap();
        assert_eq!(full.downloaded, 1);
        assert_eq!(std::fs::read(&dest).unwrap(), b);
    }
}
