//! Monta o comando que abre o jogo: classpath, argumentos da JVM e do jogo, com variáveis
//! substituídas e o token sempre mascarado em qualquer exibição.

use crate::library::ResolvedLibrary;
use crate::platform::{Arch, OsName, Platform};
use crate::rules;
use crate::version::{Argument, VersionJson};
use std::collections::BTreeMap;
use std::fmt;
use std::path::{Path, PathBuf};

/// Dados da conta para o jogo.
#[derive(Clone, PartialEq, Eq)]
pub struct AuthInfo {
    pub player_name: String,
    /// UUID com hífens.
    pub uuid: String,
    pub access_token: String,
    /// `msa` (Microsoft) ou `legacy` (offline).
    pub user_type: String,
    pub xuid: Option<String>,
    pub client_id: Option<String>,
}

impl AuthInfo {
    /// Conta offline: token `0` e tipo `legacy`, sem nenhuma chamada à Microsoft.
    #[must_use]
    pub fn offline(player_name: &str, uuid: &str) -> Self {
        Self {
            player_name: player_name.to_owned(),
            uuid: uuid.to_owned(),
            access_token: "0".into(),
            user_type: "legacy".into(),
            xuid: None,
            client_id: None,
        }
    }
}

impl fmt::Debug for AuthInfo {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("AuthInfo")
            .field("player_name", &self.player_name)
            .field("uuid", &self.uuid)
            .field("access_token", &"<oculto>")
            .field("user_type", &self.user_type)
            .finish_non_exhaustive()
    }
}

/// Servidor para entrar direto.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct QuickPlayServer {
    pub host: String,
    pub port: u16,
}

impl QuickPlayServer {
    /// Lê `host` ou `host:porta` (porta padrão 25565).
    #[must_use]
    pub fn parse(address: &str) -> Option<Self> {
        let address = address.trim();
        if address.is_empty() {
            return None;
        }
        match address.rsplit_once(':') {
            Some((host, port)) if !host.is_empty() => Some(Self {
                host: host.to_owned(),
                port: port.parse().ok()?,
            }),
            _ => Some(Self {
                host: address.to_owned(),
                port: 25565,
            }),
        }
    }
}

/// Tudo que é preciso para montar o comando.
#[derive(Debug, Clone)]
pub struct LaunchSpec<'a> {
    pub version: &'a VersionJson,
    pub libraries: &'a [ResolvedLibrary],
    pub platform: Platform,
    pub java: PathBuf,
    pub game_dir: PathBuf,
    pub libraries_dir: PathBuf,
    pub client_jar: PathBuf,
    pub assets_root: PathBuf,
    /// Pasta de `${game_assets}` (versões antigas) — normalmente igual a `assets_root`.
    pub game_assets: PathBuf,
    pub natives_dir: PathBuf,
    /// Arquivo de configuração do log4j baixado do manifesto (`logging.client`).
    pub logging_config: Option<PathBuf>,
    pub auth: AuthInfo,
    pub min_memory_mb: u32,
    pub max_memory_mb: u32,
    /// Preset de JVM + argumentos do usuário.
    pub extra_jvm_args: Vec<String>,
    pub extra_game_args: Vec<String>,
    pub resolution: Option<(u32, u32)>,
    pub fullscreen: bool,
    pub quick_play: Option<QuickPlayServer>,
    pub launcher_version: String,
}

/// Comando pronto. Use `Display` para mostrar com o token mascarado.
#[derive(Clone, PartialEq, Eq)]
pub struct LaunchCommand {
    pub program: PathBuf,
    pub args: Vec<String>,
    pub cwd: PathBuf,
    /// Valores que nunca podem aparecer em logs.
    pub secrets: Vec<String>,
    /// Variáveis de ambiente extras para o jogo (ex.: IPC). Nunca são mostradas.
    pub env: Vec<(String, String)>,
}

impl LaunchCommand {
    /// Argumentos com segredos trocados por `***`.
    #[must_use]
    pub fn masked_args(&self) -> Vec<String> {
        self.args.iter().map(|a| mask(a, &self.secrets)).collect()
    }
}

impl fmt::Debug for LaunchCommand {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.debug_struct("LaunchCommand")
            .field("program", &self.program)
            .field("args", &self.masked_args())
            .field("cwd", &self.cwd)
            .finish_non_exhaustive()
    }
}

impl fmt::Display for LaunchCommand {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "{}", self.program.display())?;
        for arg in self.masked_args() {
            if arg.contains(' ') {
                write!(f, " \"{arg}\"")?;
            } else {
                write!(f, " {arg}")?;
            }
        }
        Ok(())
    }
}

/// Troca qualquer segredo (com 2+ caracteres) por `***`.
#[must_use]
pub fn mask(text: &str, secrets: &[String]) -> String {
    secrets
        .iter()
        .filter(|s| s.len() > 1)
        .fold(text.to_owned(), |acc, s| acc.replace(s.as_str(), "***"))
}

fn path_str(p: &Path) -> String {
    p.to_string_lossy().into_owned()
}

fn substitute(arg: &str, vars: &BTreeMap<&str, String>) -> String {
    let mut out = String::with_capacity(arg.len());
    let mut rest = arg;
    while let Some(start) = rest.find("${") {
        out.push_str(&rest[..start]);
        let after = &rest[start + 2..];
        if let Some(end) = after.find('}') {
            let key = &after[..end];
            match vars.get(key) {
                Some(v) => out.push_str(v),
                None => out.push_str(&rest[start..start + 2 + end + 1]),
            }
            rest = &after[end + 1..];
        } else {
            out.push_str(&rest[start..]);
            rest = "";
        }
    }
    out.push_str(rest);
    out
}

fn expand(args: &[Argument], platform: &Platform) -> Vec<String> {
    let mut out = Vec::new();
    for arg in args {
        match arg {
            Argument::Plain(s) => out.push(s.clone()),
            Argument::Conditional { rules: r, value } => {
                if rules::allowed(r, platform) {
                    out.extend(value.values().into_iter().map(str::to_owned));
                }
            }
        }
    }
    out
}

/// Remove argumentos cuja variável não foi preenchida (e a opção `--x` antes deles).
fn drop_unresolved(args: Vec<String>) -> Vec<String> {
    let mut out: Vec<String> = Vec::with_capacity(args.len());
    for arg in args {
        if arg.contains("${") {
            if out.last().is_some_and(|prev| prev.starts_with("--")) {
                out.pop();
            }
            continue;
        }
        out.push(arg);
    }
    out
}

/// Monta o comando completo.
#[must_use]
pub fn build_command(spec: &LaunchSpec<'_>) -> LaunchCommand {
    let v = spec.version;
    let sep = spec.platform.os.classpath_separator();
    let mut classpath: Vec<String> = spec
        .libraries
        .iter()
        .filter(|l| l.classpath)
        .map(|l| path_str(&spec.libraries_dir.join(&l.path)))
        .collect();
    classpath.push(path_str(&spec.client_jar));

    let mut platform = spec.platform.clone();
    if spec.resolution.is_some() {
        platform = platform.with_feature("has_custom_resolution", true);
    }
    let modern_quick_play = v
        .arguments
        .as_ref()
        .is_some_and(|a| format!("{:?}", a.game).contains("quickPlayMultiplayer"));
    if spec.quick_play.is_some() && modern_quick_play {
        platform = platform.with_feature("is_quick_play_multiplayer", true);
    }

    let mut vars: BTreeMap<&str, String> = BTreeMap::new();
    vars.insert("auth_player_name", spec.auth.player_name.clone());
    vars.insert("version_name", v.id.clone());
    vars.insert("game_directory", path_str(&spec.game_dir));
    vars.insert("assets_root", path_str(&spec.assets_root));
    vars.insert("game_assets", path_str(&spec.game_assets));
    vars.insert(
        "assets_index_name",
        v.asset_index
            .as_ref()
            .map(|a| a.id.clone())
            .or_else(|| v.assets.clone())
            .unwrap_or_else(|| "legacy".into()),
    );
    vars.insert("auth_uuid", spec.auth.uuid.replace('-', ""));
    vars.insert("auth_access_token", spec.auth.access_token.clone());
    vars.insert(
        "auth_session",
        format!(
            "token:{}:{}",
            spec.auth.access_token,
            spec.auth.uuid.replace('-', "")
        ),
    );
    vars.insert("user_type", spec.auth.user_type.clone());
    vars.insert("user_properties", "{}".into());
    vars.insert(
        "version_type",
        v.kind.clone().unwrap_or_else(|| "release".into()),
    );
    vars.insert("natives_directory", path_str(&spec.natives_dir));
    vars.insert("launcher_name", crate::brand::BRAND_ID.into());
    vars.insert("launcher_version", spec.launcher_version.clone());
    vars.insert("classpath", classpath.join(sep));
    vars.insert("classpath_separator", sep.into());
    vars.insert("library_directory", path_str(&spec.libraries_dir));
    if let Some((w, h)) = spec.resolution {
        vars.insert("resolution_width", w.to_string());
        vars.insert("resolution_height", h.to_string());
    }
    if let Some(xuid) = &spec.auth.xuid {
        vars.insert("auth_xuid", xuid.clone());
    }
    if let Some(id) = &spec.auth.client_id {
        vars.insert("clientid", id.clone());
    }
    if let Some(server) = &spec.quick_play {
        vars.insert(
            "quickPlayMultiplayer",
            format!("{}:{}", server.host, server.port),
        );
    }

    // ---------- JVM ----------
    let mut jvm: Vec<String> = vec![
        format!("-Xms{}M", spec.min_memory_mb.min(spec.max_memory_mb)),
        format!("-Xmx{}M", spec.max_memory_mb),
    ];
    jvm.extend(spec.extra_jvm_args.iter().cloned());
    jvm.push(format!(
        "-Dminecraft.launcher.brand={}",
        crate::brand::BRAND_ID
    ));
    jvm.push(format!(
        "-Dminecraft.launcher.version={}",
        spec.launcher_version
    ));
    // Proteção extra contra Log4Shell (inofensiva nas versões já corrigidas).
    jvm.push("-Dlog4j2.formatMsgNoLookups=true".into());
    if let (Some(config), Some(logging)) = (
        &spec.logging_config,
        v.logging.as_ref().and_then(|l| l.client.as_ref()),
    ) {
        jvm.push(logging.argument.replace("${path}", &path_str(config)));
    }
    match &v.arguments {
        Some(args) if !args.jvm.is_empty() => jvm.extend(expand(&args.jvm, &platform)),
        _ => {
            // Versões antigas não trazem argumentos da JVM: usamos os mesmos do launcher oficial.
            if platform.os == OsName::Osx {
                jvm.push("-XstartOnFirstThread".into());
            }
            if platform.os == OsName::Windows {
                jvm.push("-XX:HeapDumpPath=MojangTricksIntelDriversForPerformance_javaw.exe_minecraft.exe.heapdump".into());
            }
            if platform.arch == Arch::X86 {
                jvm.push("-Xss1M".into());
            }
            jvm.push("-Djava.library.path=${natives_directory}".into());
            jvm.push("-cp".into());
            jvm.push("${classpath}".into());
        }
    }

    // ---------- jogo ----------
    let mut game: Vec<String> = match (&v.arguments, &v.minecraft_arguments) {
        (Some(args), _) if !args.game.is_empty() => expand(&args.game, &platform),
        (_, Some(legacy)) => legacy.split_whitespace().map(str::to_owned).collect(),
        _ => Vec::new(),
    };
    let has_resolution_args = game.iter().any(|a| a.contains("resolution_width"));
    if let Some((w, h)) = spec.resolution
        && !has_resolution_args
    {
        game.extend([
            "--width".into(),
            w.to_string(),
            "--height".into(),
            h.to_string(),
        ]);
    }
    if spec.fullscreen {
        game.push("--fullscreen".into());
    }
    if let Some(server) = &spec.quick_play
        && !modern_quick_play
    {
        game.extend([
            "--server".into(),
            server.host.clone(),
            "--port".into(),
            server.port.to_string(),
        ]);
    }
    game.extend(spec.extra_game_args.iter().cloned());

    let main_class = v
        .main_class
        .clone()
        .unwrap_or_else(|| "net.minecraft.client.main.Main".into());
    let jvm = drop_unresolved(jvm.iter().map(|a| substitute(a, &vars)).collect());
    let game = drop_unresolved(game.iter().map(|a| substitute(a, &vars)).collect());
    let mut args = jvm;
    args.push(main_class);
    args.extend(game);

    LaunchCommand {
        program: spec.java.clone(),
        args,
        cwd: spec.game_dir.clone(),
        secrets: vec![spec.auth.access_token.clone()],
        env: Vec::new(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::library::resolve_libraries;
    use crate::version::tests::fixture;

    fn spec<'a>(
        v: &'a VersionJson,
        libs: &'a [ResolvedLibrary],
        platform: Platform,
    ) -> LaunchSpec<'a> {
        LaunchSpec {
            version: v,
            libraries: libs,
            platform,
            java: "/java/bin/java".into(),
            game_dir: "/data/instances/pvp".into(),
            libraries_dir: "/data/libraries".into(),
            client_jar: format!("/data/versions/{0}/{0}.jar", v.jar_id()).into(),
            assets_root: "/data/assets".into(),
            game_assets: "/data/assets".into(),
            natives_dir: "/data/natives/run1".into(),
            logging_config: Some("/data/assets/log_configs/client.xml".into()),
            auth: AuthInfo::offline("Kevinho", "de04255c-6f03-3dd2-a1c5-f87c5629ba10"),
            min_memory_mb: 512,
            max_memory_mb: 2048,
            extra_jvm_args: vec!["-XX:+UseG1GC".into()],
            extra_game_args: vec![],
            resolution: None,
            fullscreen: false,
            quick_play: None,
            launcher_version: "0.1.0".into(),
        }
    }

    fn linux() -> Platform {
        Platform::new(OsName::Linux, Arch::X86_64)
    }

    /// Teste "golden": o comando da 1.8.9 offline no Linux, inteiro, exceto o classpath.
    #[test]
    fn golden_1_8_9_offline_linux() {
        let v = fixture("1.8.9");
        let libs = resolve_libraries(&v, &linux());
        let cmd = build_command(&spec(&v, &libs, linux()));
        let mut args = cmd.args.clone();
        let cp_index = args.iter().position(|a| a == "-cp").unwrap() + 1;
        assert!(args[cp_index].ends_with(":/data/versions/1.8.9/1.8.9.jar"));
        assert!(args[cp_index].contains("/data/libraries/org/lwjgl/lwjgl/lwjgl/2.9.4-nightly-20150209/lwjgl-2.9.4-nightly-20150209.jar"));
        args[cp_index] = "<classpath>".into();
        let expected: Vec<String> = [
            "-Xms512M",
            "-Xmx2048M",
            "-XX:+UseG1GC",
            "-Dminecraft.launcher.brand=RixsClient",
            "-Dminecraft.launcher.version=0.1.0",
            "-Dlog4j2.formatMsgNoLookups=true",
            "-Dlog4j.configurationFile=/data/assets/log_configs/client.xml",
            "-Djava.library.path=/data/natives/run1",
            "-cp",
            "<classpath>",
            "net.minecraft.client.main.Main",
            "--username",
            "Kevinho",
            "--version",
            "1.8.9",
            "--gameDir",
            "/data/instances/pvp",
            "--assetsDir",
            "/data/assets",
            "--assetIndex",
            "1.8",
            "--uuid",
            "de04255c6f033dd2a1c5f87c5629ba10",
            "--accessToken",
            "0",
            "--userProperties",
            "{}",
            "--userType",
            "legacy",
        ]
        .iter()
        .map(|s| (*s).to_owned())
        .collect();
        assert_eq!(args, expected);
    }

    #[test]
    fn modern_version_with_quick_play_and_resolution() {
        let v = fixture("1.21.11");
        let libs = resolve_libraries(&v, &linux());
        let mut s = spec(&v, &libs, linux());
        s.quick_play = QuickPlayServer::parse("play.exemplo.com");
        s.resolution = Some((1280, 720));
        let cmd = build_command(&s);
        let joined = cmd.args.join(" ");
        assert!(
            joined.contains("--quickPlayMultiplayer play.exemplo.com:25565"),
            "{joined}"
        );
        assert!(joined.contains("--width 1280 --height 720"));
        assert!(!joined.contains("--server "));
        assert!(!joined.contains("${"), "variável sem valor: {joined}");
        assert!(!joined.contains("--demo"));
        assert!(!joined.contains("quickPlaySingleplayer"));
        // Sem clientId/xuid na conta offline: as opções somem em vez de ir vazias.
        assert!(!joined.contains("--clientId"));
        assert!(!joined.contains("--xuid"));
        assert!(joined.contains("-Djava.library.path=/data/natives/run1"));
        let main = cmd
            .args
            .iter()
            .position(|a| a == "net.minecraft.client.main.Main")
            .unwrap();
        assert!(cmd.args[..main].iter().any(|a| a == "-cp"));
    }

    #[test]
    fn legacy_quick_play_uses_server_and_port() {
        let v = fixture("1.8.9");
        let libs = resolve_libraries(&v, &linux());
        let mut s = spec(&v, &libs, linux());
        s.quick_play = QuickPlayServer::parse("mc.exemplo.com.br:25570");
        let joined = build_command(&s).args.join(" ");
        assert!(joined.ends_with("--server mc.exemplo.com.br --port 25570"));
    }

    #[test]
    fn macos_gets_start_on_first_thread_and_windows_uses_semicolons() {
        for id in ["1.8.9", "1.21.11"] {
            let v = fixture(id);
            let mac = Platform::new(OsName::Osx, Arch::Aarch64);
            let libs = resolve_libraries(&v, &mac);
            let cmd = build_command(&spec(&v, &libs, mac));
            assert!(cmd.args.iter().any(|a| a == "-XstartOnFirstThread"), "{id}");

            let win = Platform::new(OsName::Windows, Arch::X86_64);
            let libs = resolve_libraries(&v, &win);
            let cmd = build_command(&spec(&v, &libs, win));
            let cp = &cmd.args[cmd.args.iter().position(|a| a == "-cp").unwrap() + 1];
            assert!(cp.contains(';') && !cp.contains(":/data"), "{id}");
            assert!(!cmd.args.iter().any(|a| a == "-XstartOnFirstThread"));
        }
    }

    #[test]
    fn token_is_masked_everywhere() {
        let v = fixture("1.21.11");
        let libs = resolve_libraries(&v, &linux());
        let mut s = spec(&v, &libs, linux());
        s.auth = AuthInfo {
            access_token: "eyJsecret.token.value".into(),
            user_type: "msa".into(),
            ..AuthInfo::offline("Kevinho", "de04255c-6f03-3dd2-a1c5-f87c5629ba10")
        };
        let cmd = build_command(&s);
        assert!(cmd.args.iter().any(|a| a == "eyJsecret.token.value"));
        assert!(!cmd.to_string().contains("eyJsecret"));
        assert!(!format!("{cmd:?}").contains("eyJsecret"));
        assert!(!format!("{:?}", s.auth).contains("eyJsecret"));
        assert!(cmd.to_string().contains("--accessToken ***"));
    }

    #[test]
    fn fabric_command_uses_knot_and_fabric_libraries() {
        let v = fixture("fabric-loader-1.21.11").merge_onto(fixture("1.21.11"));
        let libs = resolve_libraries(&v, &linux());
        let cmd = build_command(&spec(&v, &libs, linux()));
        assert!(
            cmd.args
                .iter()
                .any(|a| a == "net.fabricmc.loader.impl.launch.knot.KnotClient")
        );
        assert!(cmd.args.iter().any(|a| a.starts_with("-DFabricMcEmu=")));
        let cp = &cmd.args[cmd.args.iter().position(|a| a == "-cp").unwrap() + 1];
        assert!(cp.contains("fabric-loader"));
        assert!(cp.ends_with("/data/versions/1.21.11/1.21.11.jar"));
    }

    #[test]
    fn every_fixture_builds_a_clean_command() {
        for id in [
            "1.7.10", "1.8.9", "1.12.2", "1.16.5", "1.20.1", "1.21.1", "1.21.11", "26.3",
        ] {
            let v = fixture(id);
            let libs = resolve_libraries(&v, &linux());
            let cmd = build_command(&spec(&v, &libs, linux()));
            let joined = cmd.args.join(" ");
            assert!(!joined.contains("${"), "{id}: {joined}");
            assert!(joined.contains("--username Kevinho"), "{id}");
            assert!(joined.contains("-Xmx2048M"), "{id}");
        }
    }

    #[test]
    fn parses_server_addresses() {
        assert_eq!(
            QuickPlayServer::parse("a.com"),
            Some(QuickPlayServer {
                host: "a.com".into(),
                port: 25565
            })
        );
        assert_eq!(
            QuickPlayServer::parse("a.com:1234"),
            Some(QuickPlayServer {
                host: "a.com".into(),
                port: 1234
            })
        );
        assert_eq!(QuickPlayServer::parse("a.com:x"), None);
        assert_eq!(QuickPlayServer::parse(" "), None);
    }
}
