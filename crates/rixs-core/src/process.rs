//! Abre o processo do jogo, transmite os logs (com nível e sem segredos) e detecta crashes.

use crate::launch::{LaunchCommand, mask};
use regex::Regex;
use std::path::{Path, PathBuf};
use std::process::Stdio;
use std::sync::LazyLock;
use std::time::SystemTime;
use tokio::io::{AsyncBufReadExt, BufReader};

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord)]
pub enum LogLevel {
    Trace,
    Debug,
    Info,
    Warn,
    Error,
    Fatal,
    /// Linha sem nível reconhecível (por exemplo, saída crua do Java).
    Unknown,
}

impl LogLevel {
    fn parse(s: &str) -> Self {
        match s.to_ascii_uppercase().as_str() {
            "TRACE" => Self::Trace,
            "DEBUG" => Self::Debug,
            "INFO" => Self::Info,
            "WARN" | "WARNING" => Self::Warn,
            "ERROR" | "SEVERE" => Self::Error,
            "FATAL" => Self::Fatal,
            _ => Self::Unknown,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LogLine {
    pub level: LogLevel,
    pub text: String,
    pub logger: Option<String>,
    pub thread: Option<String>,
}

static PLAIN_LEVEL: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"\[(?:[^\]]*/)?(TRACE|DEBUG|INFO|WARN|WARNING|ERROR|SEVERE|FATAL)\]")
        .expect("regex")
});
static XML_ATTR: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r#"(\w+)="([^"]*)""#).expect("regex"));

fn cdata(block: &str, tag: &str) -> Option<String> {
    let open = format!("<log4j:{tag}>");
    let start = block.find(&open)? + open.len();
    let end = block[start..].find(&format!("</log4j:{tag}>"))? + start;
    let inner = &block[start..end];
    let inner = inner
        .trim()
        .strip_prefix("<![CDATA[")
        .and_then(|s| s.strip_suffix("]]>"))
        .unwrap_or(inner.trim());
    Some(inner.to_owned())
}

/// Lê a saída do jogo. Os configs de log da Mojang escrevem eventos em XML (`<log4j:Event>`);
/// este parser junta as linhas de cada evento e devolve o texto limpo.
#[derive(Debug, Default)]
pub struct LogParser {
    buffer: Option<String>,
}

impl LogParser {
    /// Alimenta uma linha. Devolve zero ou mais linhas prontas.
    pub fn feed(&mut self, line: &str) -> Vec<LogLine> {
        if let Some(buf) = &mut self.buffer {
            buf.push_str(line);
            buf.push('\n');
            if line.contains("</log4j:Event>") {
                let block = self.buffer.take().unwrap_or_default();
                return vec![Self::parse_event(&block)];
            }
            return Vec::new();
        }
        if line.trim_start().starts_with("<log4j:Event") {
            if line.contains("</log4j:Event>") {
                return vec![Self::parse_event(line)];
            }
            self.buffer = Some(format!("{line}\n"));
            return Vec::new();
        }
        let level = PLAIN_LEVEL
            .captures(line)
            .map_or(LogLevel::Unknown, |c| LogLevel::parse(&c[1]));
        vec![LogLine {
            level,
            text: line.to_owned(),
            logger: None,
            thread: None,
        }]
    }

    fn parse_event(block: &str) -> LogLine {
        let header_end = block.find('>').unwrap_or(block.len());
        let mut level = LogLevel::Unknown;
        let mut logger = None;
        let mut thread = None;
        for cap in XML_ATTR.captures_iter(&block[..header_end]) {
            match &cap[1] {
                "level" => level = LogLevel::parse(&cap[2]),
                "logger" => logger = Some(cap[2].to_owned()),
                "thread" => thread = Some(cap[2].to_owned()),
                _ => {}
            }
        }
        let mut text = cdata(block, "Message").unwrap_or_default();
        if let Some(throwable) = cdata(block, "Throwable") {
            text.push('\n');
            text.push_str(&throwable);
        }
        LogLine {
            level,
            text,
            logger,
            thread,
        }
    }
}

/// Como o jogo terminou.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct GameExit {
    pub code: Option<i32>,
    /// `crash-reports/crash-*.txt` criado nesta execução.
    pub crash_report: Option<PathBuf>,
    /// `hs_err_pid*.log`: a própria JVM quebrou (geralmente driver de vídeo).
    pub jvm_crash_log: Option<PathBuf>,
}

impl GameExit {
    /// O jogo fechou de forma inesperada?
    #[must_use]
    pub fn crashed(&self) -> bool {
        self.code != Some(0) || self.crash_report.is_some() || self.jvm_crash_log.is_some()
    }
}

fn newest_since(dir: &Path, since: SystemTime, accept: impl Fn(&str) -> bool) -> Option<PathBuf> {
    std::fs::read_dir(dir)
        .ok()?
        .flatten()
        .filter(|e| accept(&e.file_name().to_string_lossy()))
        .filter_map(|e| Some((e.metadata().ok()?.modified().ok()?, e.path())))
        .filter(|(modified, _)| *modified >= since)
        .max_by_key(|(modified, _)| *modified)
        .map(|(_, p)| p)
}

/// Procura relatórios de crash criados depois de `since`.
#[must_use]
pub fn detect_crash_files(
    game_dir: &Path,
    since: SystemTime,
) -> (Option<PathBuf>, Option<PathBuf>) {
    let report = newest_since(&game_dir.join("crash-reports"), since, |n| {
        n.starts_with("crash-") && n.ends_with(".txt")
    });
    let hs_err = newest_since(game_dir, since, |n| {
        n.starts_with("hs_err_pid") && n.ends_with(".log")
    });
    (report, hs_err)
}

/// Abre o jogo e espera ele fechar. Cada linha de log passa por `on_line`, já sem segredos.
/// A pasta de natives da execução é apagada no final.
///
/// # Errors
/// Se o Java não puder ser iniciado.
pub async fn run_game(
    command: &LaunchCommand,
    natives_dir: &Path,
    mut on_line: impl FnMut(LogLine),
) -> std::io::Result<GameExit> {
    std::fs::create_dir_all(&command.cwd)?;
    let started = SystemTime::now();
    let mut child = tokio::process::Command::new(&command.program)
        .args(&command.args)
        .current_dir(&command.cwd)
        .envs(command.env.iter().map(|(k, v)| (k.as_str(), v.as_str())))
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .kill_on_drop(true)
        .spawn()?;

    let (tx, mut rx) = tokio::sync::mpsc::unbounded_channel::<(bool, String)>();
    if let Some(out) = child.stdout.take() {
        let tx = tx.clone();
        tokio::spawn(async move {
            let mut lines = BufReader::new(out).lines();
            while let Ok(Some(l)) = lines.next_line().await {
                let _ = tx.send((false, l));
            }
        });
    }
    if let Some(err) = child.stderr.take() {
        let tx = tx.clone();
        tokio::spawn(async move {
            let mut lines = BufReader::new(err).lines();
            while let Ok(Some(l)) = lines.next_line().await {
                let _ = tx.send((true, l));
            }
        });
    }
    drop(tx);

    let mut parser = LogParser::default();
    while let Some((is_stderr, raw)) = rx.recv().await {
        for mut line in parser.feed(&raw) {
            line.text = mask(&line.text, &command.secrets);
            if line.text.starts_with("Picked up ") {
                // Aviso informativo do próprio Java sobre variáveis de ambiente.
                line.level = LogLevel::Info;
            } else if is_stderr && line.level == LogLevel::Unknown {
                line.level = LogLevel::Error;
            }
            on_line(line);
        }
    }
    let status = child.wait().await?;
    let (crash_report, jvm_crash_log) = detect_crash_files(&command.cwd, started);
    if let Err(e) = std::fs::remove_dir_all(natives_dir)
        && e.kind() != std::io::ErrorKind::NotFound
    {
        tracing::warn!("não foi possível apagar {}: {e}", natives_dir.display());
    }
    Ok(GameExit {
        code: status.code(),
        crash_report,
        jvm_crash_log,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_multiline_log4j_xml_events() {
        let mut p = LogParser::default();
        assert!(p.feed(r#"<log4j:Event logger="net.minecraft.client.Minecraft" timestamp="1" level="INFO" thread="Render thread">"#).is_empty());
        assert!(
            p.feed("  <log4j:Message><![CDATA[Setting user: Kevinho]]></log4j:Message>")
                .is_empty()
        );
        let out = p.feed("</log4j:Event>");
        assert_eq!(out.len(), 1);
        assert_eq!(out[0].level, LogLevel::Info);
        assert_eq!(out[0].text, "Setting user: Kevinho");
        assert_eq!(out[0].thread.as_deref(), Some("Render thread"));
        assert_eq!(
            out[0].logger.as_deref(),
            Some("net.minecraft.client.Minecraft")
        );
    }

    #[test]
    fn includes_throwables() {
        let mut p = LogParser::default();
        let block = [
            r#"<log4j:Event logger="x" timestamp="1" level="ERROR" thread="main">"#,
            "<log4j:Message><![CDATA[Falhou]]></log4j:Message>",
            "<log4j:Throwable><![CDATA[java.lang.RuntimeException: boom",
            "\tat a.b(C.java:1)",
            "]]></log4j:Throwable>",
            "</log4j:Event>",
        ];
        let out: Vec<_> = block.iter().flat_map(|l| p.feed(l)).collect();
        assert_eq!(out[0].level, LogLevel::Error);
        assert!(
            out[0]
                .text
                .starts_with("Falhou\njava.lang.RuntimeException: boom")
        );
    }

    #[test]
    fn detects_plain_text_levels() {
        let mut p = LogParser::default();
        assert_eq!(
            p.feed("[12:00:00] [Render thread/WARN]: cuidado")[0].level,
            LogLevel::Warn
        );
        assert_eq!(
            p.feed("[12:00:00] [main/INFO]: oi")[0].level,
            LogLevel::Info
        );
        assert_eq!(
            p.feed("Exception in thread main")[0].level,
            LogLevel::Unknown
        );
    }

    #[test]
    fn finds_only_new_crash_reports() {
        let dir = tempfile::tempdir().unwrap();
        let reports = dir.path().join("crash-reports");
        std::fs::create_dir_all(&reports).unwrap();
        std::fs::write(reports.join("crash-old.txt"), "x").unwrap();
        let since = SystemTime::now() + std::time::Duration::from_secs(3600);
        assert_eq!(detect_crash_files(dir.path(), since), (None, None));
        let since = SystemTime::UNIX_EPOCH;
        std::fs::write(dir.path().join("hs_err_pid42.log"), "x").unwrap();
        let (report, hs) = detect_crash_files(dir.path(), since);
        assert_eq!(report, Some(reports.join("crash-old.txt")));
        assert_eq!(hs, Some(dir.path().join("hs_err_pid42.log")));
    }

    #[cfg(unix)]
    #[tokio::test]
    async fn runs_a_process_masks_secrets_and_reports_exit_code() {
        let dir = tempfile::tempdir().unwrap();
        let natives = dir.path().join("natives/run");
        std::fs::create_dir_all(&natives).unwrap();
        let cmd = LaunchCommand {
            program: "/bin/sh".into(),
            args: vec![
                "-c".into(),
                "echo '[main/INFO]: token=SEGREDO123'; echo erro >&2; exit 3".into(),
            ],
            cwd: dir.path().join("game"),
            secrets: vec!["SEGREDO123".into()],
            env: vec![],
        };
        let mut lines = Vec::new();
        let exit = run_game(&cmd, &natives, |l| lines.push(l)).await.unwrap();
        assert_eq!(exit.code, Some(3));
        assert!(exit.crashed());
        assert!(
            lines
                .iter()
                .any(|l| l.text == "[main/INFO]: token=***" && l.level == LogLevel::Info)
        );
        assert!(
            lines
                .iter()
                .any(|l| l.text == "erro" && l.level == LogLevel::Error)
        );
        assert!(!natives.exists(), "pasta de natives deve ser apagada");
    }
}
