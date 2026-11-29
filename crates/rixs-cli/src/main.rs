//! `rixs`: linha de comando do Rixs Launcher, usada para testes e automação.
//!
//! Exemplos:
//!   rixs versions
//!   rixs install 1.8.9
//!   rixs launch --version 1.8.9 --offline Kevinho
//!   rixs launch --version latest --offline Kevinho --server play.exemplo.com --dry-run

use clap::{Parser, Subcommand};
use rixs_auth::AccountKind;
use rixs_auth::accounts::{AccountManager, GameSession};
use rixs_auth::config::MsaConfig;
use rixs_auth::i18n::Locale;
use rixs_auth::vault::KeyringVault;
use rixs_core::download::{DownloadOptions, VerifyMode};
use rixs_core::install::{InstalledVersion, Installer, Stage};
use rixs_core::jvm::JvmPreset;
use rixs_core::launch::{AuthInfo, LaunchSpec, QuickPlayServer, build_command};
use rixs_core::manifest::{Source, VersionManifest};
use rixs_core::paths::DataDirs;
use rixs_core::process::{LogLevel, run_game};
use rixs_core::settings::LauncherSettings;
use std::io::Write;
use std::path::PathBuf;
use std::process::ExitCode;
use std::sync::atomic::Ordering;
use std::time::{Duration, Instant};

#[derive(Parser)]
#[command(name = "rixs", version, about = "Rixs Launcher pela linha de comando")]
struct Cli {
    /// Pasta de dados (padrão: a do sistema, ou RIXS_DATA_DIR).
    #[arg(long, global = true)]
    data_dir: Option<PathBuf>,
    #[command(subcommand)]
    command: Command,
}

#[derive(Subcommand)]
enum Command {
    /// Lista as versões do Minecraft.
    Versions {
        /// Inclui snapshots e versões antigas (beta/alpha).
        #[arg(long)]
        all: bool,
    },
    /// Baixa tudo que uma versão precisa.
    Install { version: String },
    /// Confere o hash de todos os arquivos da versão e baixa de novo o que estiver errado.
    Verify { version: String },
    /// Abre o jogo.
    Launch {
        /// Versão (ou `latest`).
        #[arg(long)]
        version: String,
        /// Nick da conta offline (não precisa estar salva).
        #[arg(long, conflicts_with = "account", required_unless_present = "account")]
        offline: Option<String>,
        /// Conta salva (nome ou id), Microsoft ou offline.
        #[arg(long)]
        account: Option<String>,
        /// RAM máxima em MB.
        #[arg(long, default_value_t = 2048)]
        ram: u32,
        /// Preset de JVM: balanced, low-end, modern-zgc ou custom.
        #[arg(long, default_value = "balanced")]
        preset: String,
        /// Entra direto neste servidor (host ou host:porta).
        #[arg(long)]
        server: Option<String>,
        /// Pasta do jogo (padrão: a pasta global).
        #[arg(long)]
        game_dir: Option<PathBuf>,
        /// Só mostra o comando, sem abrir o jogo.
        #[arg(long)]
        dry_run: bool,
    },
    /// Mostra os Javas encontrados no computador.
    Java,
    /// Lista as contas salvas.
    Accounts,
    /// Entra com uma conta Microsoft (original).
    Login {
        /// Usa um código para digitar em outro aparelho, em vez de abrir o navegador.
        #[arg(long)]
        device_code: bool,
        /// Adiciona uma conta offline com este nick em vez de entrar com a Microsoft.
        #[arg(long)]
        offline: Option<String>,
    },
    /// Sai e esquece uma conta (apaga os tokens do cofre do sistema).
    Logout { account: String },
}

fn accounts_manager(dirs: &DataDirs) -> AccountManager<KeyringVault> {
    AccountManager::new(dirs.accounts_json(), KeyringVault, MsaConfig::from_env())
}

fn open_in_browser(url: &str) {
    let opened = if cfg!(target_os = "windows") {
        std::process::Command::new("cmd")
            .args(["/C", "start", "", url])
            .spawn()
    } else if cfg!(target_os = "macos") {
        std::process::Command::new("open").arg(url).spawn()
    } else {
        std::process::Command::new("xdg-open").arg(url).spawn()
    };
    if opened.is_err() {
        eprintln!("Abra este link no navegador para entrar:\n{url}");
    } else {
        eprintln!("Abrimos o navegador. Se nada aparecer, use este link:\n{url}");
    }
}

fn spawn_progress(options: &DownloadOptions) -> tokio::task::JoinHandle<()> {
    let progress = options.progress.clone();
    tokio::spawn(async move {
        let start = Instant::now();
        loop {
            tokio::time::sleep(Duration::from_millis(700)).await;
            let (done, total, bytes, total_bytes) = progress.snapshot();
            if total == 0 {
                continue;
            }
            let pct = if total_bytes > 0 {
                bytes * 100 / total_bytes.max(1)
            } else {
                0
            };
            let speed = bytes as f64 / start.elapsed().as_secs_f64().max(0.1) / 1_048_576.0;
            eprint!(
                "\r  {pct:>3}%  {done}/{total} arquivos  {:.1}/{:.1} MB  {speed:.1} MB/s   ",
                bytes as f64 / 1_048_576.0,
                total_bytes as f64 / 1_048_576.0
            );
        }
    })
}

async fn install(
    dirs: &DataDirs,
    version: &str,
    verify: VerifyMode,
) -> Result<InstalledVersion, String> {
    let settings = LauncherSettings::load(&dirs.launcher_json()).unwrap_or_default();
    let options = DownloadOptions {
        concurrency: settings.concurrent_downloads,
        verify,
        ..Default::default()
    };
    let ticker = spawn_progress(&options);
    let installer = Installer::new(dirs.clone(), options.clone());
    let started = Instant::now();
    let result = installer
        .install(version, |stage| {
            if stage == Stage::Java || stage == Stage::Finishing {
                options.progress.total_files.store(0, Ordering::Relaxed);
            }
            eprintln!("\n▸ {}", stage.label_pt());
        })
        .await;
    ticker.abort();
    let installed = result.map_err(|e| e.to_string())?;
    eprintln!(
        "\n✔ {} pronta em {:.1} s",
        installed.version.id,
        started.elapsed().as_secs_f64()
    );
    Ok(installed)
}

async fn run(cli: Cli) -> Result<(), String> {
    let dirs = cli
        .data_dir
        .map_or_else(DataDirs::default_location, DataDirs::new);
    match cli.command {
        Command::Versions { all } => {
            let client = rixs_core::http::client();
            let (manifest, source) = VersionManifest::fetch(&client, &dirs.meta())
                .await
                .map_err(|e| e.to_string())?;
            if source == Source::Cache {
                eprintln!("(sem internet: usando a lista salva)");
            }
            let kinds: &[&str] = if all {
                &["release", "snapshot", "old_beta", "old_alpha"]
            } else {
                &["release"]
            };
            // Ignora "pipe fechado" (por exemplo, `rixs versions | head`).
            let mut out = std::io::stdout().lock();
            let _ = writeln!(
                out,
                "Mais recente: {} (snapshot: {})",
                manifest.latest.release, manifest.latest.snapshot
            );
            for v in manifest.filter(kinds) {
                if writeln!(out, "{:<24} {}", v.id, v.kind).is_err() {
                    break;
                }
            }
        }
        Command::Install { version } => {
            install(&dirs, &version, VerifyMode::Fast).await?;
        }
        Command::Verify { version } => {
            install(&dirs, &version, VerifyMode::Full).await?;
            eprintln!("Todos os arquivos conferidos.");
        }
        Command::Java => {
            let found = rixs_core::java::detect_installed().await;
            if found.is_empty() {
                println!(
                    "Nenhum Java encontrado. O launcher baixa o certo sozinho ao abrir o jogo."
                );
            }
            for j in found {
                println!(
                    "Java {:<3} {:<14} {:<8} {}",
                    j.major,
                    j.version,
                    j.arch,
                    j.path.display()
                );
            }
        }
        Command::Accounts => {
            let file = accounts_manager(&dirs).load().map_err(|e| e.to_string())?;
            if file.accounts.is_empty() {
                println!("Nenhuma conta. Use `rixs login` ou `rixs login --offline SeuNick`.");
            }
            for a in file.accounts {
                let mark = if file.selected.as_deref() == Some(a.id.as_str()) {
                    "*"
                } else {
                    " "
                };
                let kind = match a.kind {
                    AccountKind::Microsoft => "Microsoft",
                    AccountKind::Offline => "Offline",
                };
                println!("{mark} {:<16} {:<9} {}", a.name, kind, a.uuid);
            }
        }
        Command::Login {
            device_code,
            offline,
        } => {
            let manager = accounts_manager(&dirs);
            if let Some(nick) = offline {
                let a = manager.add_offline(&nick).map_err(|e| e.to_string())?;
                eprintln!("✔ Conta offline {} adicionada.", a.name);
                return Ok(());
            }
            let preferred = LauncherSettings::load(&dirs.launcher_json())
                .ok()
                .and_then(|s| s.locale);
            let locale = Locale::detect(preferred.as_deref());
            let tokens = if device_code {
                let code = manager
                    .oauth()
                    .start_device_code()
                    .await
                    .map_err(|e| e.message(locale))?;
                eprintln!(
                    "Abra {} e digite o código: {}",
                    code.verification_uri, code.user_code
                );
                manager
                    .oauth()
                    .poll_device_code(&code)
                    .await
                    .map_err(|e| e.message(locale))?
            } else {
                manager
                    .oauth()
                    .login_with_browser(locale, open_in_browser)
                    .await
                    .map_err(|e| e.message(locale))?
            };
            let a = manager
                .add_microsoft(tokens)
                .await
                .map_err(|e| e.message(locale))?;
            eprintln!("✔ Conectado como {} (conta Microsoft).", a.name);
        }
        Command::Logout { account } => {
            let a = accounts_manager(&dirs)
                .remove(&account)
                .map_err(|e| e.to_string())?;
            eprintln!("✔ Conta {} removida deste computador.", a.name);
        }
        Command::Launch {
            version,
            offline,
            account,
            ram,
            preset,
            server,
            game_dir,
            dry_run,
        } => {
            let session = match (offline, account) {
                (Some(nick), _) => {
                    let o = rixs_auth::offline::OfflineAccount::new(&nick)
                        .map_err(|e| e.to_string())?;
                    GameSession {
                        name: o.nick,
                        uuid: o.uuid,
                        access_token: "0".into(),
                        user_type: "legacy".into(),
                    }
                }
                (None, Some(name)) => accounts_manager(&dirs)
                    .session(&name)
                    .await
                    .map_err(|e| e.to_string())?,
                (None, None) => return Err("use --offline <nick> ou --account <conta>".into()),
            };
            let preset: JvmPreset = serde_json_from_kebab(&preset)?;
            let installed = install(&dirs, &version, VerifyMode::Fast).await?;
            let game_dir = game_dir.unwrap_or_else(|| dirs.global());
            let run_id = format!("{}", std::process::id());
            let natives_dir = dirs.natives(&run_id);
            let game_assets = match &installed.asset_index {
                Some(index) => index
                    .materialize(
                        &installed
                            .version
                            .asset_index
                            .as_ref()
                            .map(|a| a.id.clone())
                            .unwrap_or_default(),
                        &dirs.assets(),
                        &game_dir,
                    )
                    .map_err(|e| e.to_string())?,
                None => dirs.assets(),
            };
            let java_major = installed
                .version
                .java_version
                .as_ref()
                .map_or(8, |j| j.major_version);
            let spec = LaunchSpec {
                version: &installed.version,
                libraries: &installed.libraries,
                platform: rixs_core::platform::Platform::current(),
                java: installed.java.clone(),
                game_dir: game_dir.clone(),
                libraries_dir: dirs.libraries(),
                client_jar: installed.client_jar.clone(),
                assets_root: dirs.assets(),
                game_assets,
                natives_dir: natives_dir.clone(),
                logging_config: installed.logging_config.clone(),
                auth: AuthInfo {
                    player_name: session.name.clone(),
                    uuid: session.uuid.clone(),
                    access_token: session.access_token.clone(),
                    user_type: session.user_type.clone(),
                    xuid: None,
                    client_id: None,
                },
                min_memory_mb: 512,
                max_memory_mb: ram,
                extra_jvm_args: preset.args(java_major),
                extra_game_args: Vec::new(),
                resolution: None,
                fullscreen: false,
                quick_play: server.as_deref().and_then(QuickPlayServer::parse),
                launcher_version: rixs_core::VERSION.into(),
            };
            let command = build_command(&spec);
            eprintln!("\nComando:\n{command}\n");
            if dry_run {
                return Ok(());
            }
            rixs_core::natives::extract_natives(
                &installed.libraries,
                &dirs.libraries(),
                &natives_dir,
            )
            .map_err(|e| format!("erro ao extrair natives: {e}"))?;
            let kind = if session.user_type == "msa" {
                "conta original"
            } else {
                "offline"
            };
            eprintln!(
                "▸ Abrindo o Minecraft {} como {} ({kind})…",
                installed.version.id, session.name
            );
            let exit = run_game(&command, &natives_dir, |line| {
                let tag = match line.level {
                    LogLevel::Error | LogLevel::Fatal => "\x1b[31mERRO\x1b[0m",
                    LogLevel::Warn => "\x1b[33mAVISO\x1b[0m",
                    LogLevel::Info => "\x1b[36mINFO\x1b[0m",
                    _ => "     ",
                };
                println!("{tag} {}", line.text);
            })
            .await
            .map_err(|e| format!("não foi possível abrir o Java: {e}"))?;
            if exit.crashed() {
                eprintln!(
                    "\n✖ O jogo fechou inesperadamente (código {:?}).",
                    exit.code
                );
                if let Some(r) = exit.crash_report {
                    eprintln!("  Relatório de crash: {}", r.display());
                }
                if let Some(r) = exit.jvm_crash_log {
                    eprintln!(
                        "  Crash da JVM (geralmente driver de vídeo): {}",
                        r.display()
                    );
                }
                return Err("o jogo fechou com erro".into());
            }
            eprintln!("\n✔ Jogo fechado normalmente.");
        }
    }
    Ok(())
}

fn serde_json_from_kebab(name: &str) -> Result<JvmPreset, String> {
    match name {
        "balanced" => Ok(JvmPreset::Balanced),
        "low-end" => Ok(JvmPreset::LowEnd),
        "modern-zgc" => Ok(JvmPreset::ModernZgc),
        "custom" => Ok(JvmPreset::Custom),
        other => Err(format!(
            "preset desconhecido: {other} (use balanced, low-end, modern-zgc ou custom)"
        )),
    }
}

#[tokio::main]
async fn main() -> ExitCode {
    tracing_subscriber::fmt()
        .with_env_filter(
            tracing_subscriber::EnvFilter::try_from_env("RIXS_LOG")
                .unwrap_or_else(|_| "warn".into()),
        )
        .with_writer(std::io::stderr)
        .init();
    match run(Cli::parse()).await {
        Ok(()) => ExitCode::SUCCESS,
        Err(e) => {
            eprintln!("\n✖ {e}");
            ExitCode::FAILURE
        }
    }
}
