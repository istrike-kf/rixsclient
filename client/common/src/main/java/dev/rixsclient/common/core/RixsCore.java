package dev.rixsclient.common.core;

import dev.rixsclient.common.RixsClientInfo;
import dev.rixsclient.common.config.ConfigManager;
import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.game.Game;
import dev.rixsclient.common.hud.HudRenderer;
import dev.rixsclient.common.i18n.Lang;
import dev.rixsclient.common.module.ModuleManager;
import dev.rixsclient.common.modules.ArmorStatusModule;
import dev.rixsclient.common.modules.CoordinatesModule;
import dev.rixsclient.common.modules.CpsModule;
import dev.rixsclient.common.modules.CrosshairModule;
import dev.rixsclient.common.modules.FpsModule;
import dev.rixsclient.common.modules.HudStyleModule;
import dev.rixsclient.common.modules.KeystrokesModule;
import dev.rixsclient.common.modules.ModuleContext;
import dev.rixsclient.common.modules.PingModule;
import dev.rixsclient.common.modules.PotionStatusModule;
import dev.rixsclient.common.modules.ToggleSprintModule;
import dev.rixsclient.common.modules.ZoomModule;
import dev.rixsclient.common.ui.ModMenuScreen;
import dev.rixsclient.common.ui.UiScreen;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Núcleo do Rixs Client: cria os módulos, carrega a config, desenha o HUD e abre o menu de mods. O
 * adaptador da versão cria uma instância e repassa os eventos do jogo.
 */
public final class RixsCore {
    /** Tecla que abre o menu de mods (Right Shift no LWJGL). */
    public static final int MENU_KEY = 54;

    private final Game game;
    private final ModuleManager modules;
    private final ConfigManager config;
    private final HudStyleModule style;
    private Lang lang;
    private final Consumer<UiScreen> openScreen;

    public RixsCore(Game game, Path configDir, Consumer<UiScreen> openScreen) {
        this.game = game;
        this.openScreen = openScreen;
        this.lang = Lang.load(Lang.fromGameLanguage(game.language()));
        this.modules = new ModuleManager(game, System::currentTimeMillis);
        this.style = new HudStyleModule();
        ModuleContext ctx = new ModuleContext(() -> lang, () -> style, System::currentTimeMillis);
        CpsModule cps = new CpsModule(ctx);
        modules.register(style);
        modules.register(new FpsModule(ctx));
        modules.register(cps);
        modules.register(new PingModule(ctx));
        modules.register(new KeystrokesModule(ctx, cps));
        modules.register(new ArmorStatusModule(ctx));
        modules.register(new PotionStatusModule(ctx));
        modules.register(new CoordinatesModule(ctx));
        modules.register(new ToggleSprintModule(ctx));
        modules.register(new ZoomModule(ctx));
        modules.register(new CrosshairModule(ctx));
        modules.register(new dev.rixsclient.common.modules.PerformanceModule(ctx));
        for (dev.rixsclient.common.module.Module m :
                dev.rixsclient.common.modules.ExtraModules.create(ctx)) {
            modules.register(m);
        }
        for (dev.rixsclient.common.module.Module m :
                dev.rixsclient.common.modules.WorldModules.create(ctx)) {
            modules.register(m);
        }
        for (dev.rixsclient.common.module.Module m :
                dev.rixsclient.common.modules.MinigameModules.create(
                        ctx, MinigamePacks.bundled())) {
            modules.register(m);
        }
        for (dev.rixsclient.common.module.Module m :
                dev.rixsclient.common.modules.QolModules.create(ctx)) {
            modules.register(m);
        }
        dev.rixsclient.common.modules.TurboModule turbo =
                new dev.rixsclient.common.modules.TurboModule();
        modules.register(turbo);
        this.emotes =
                new dev.rixsclient.common.modules.EmoteModule(
                        ctx,
                        () ->
                                openScreen.accept(
                                        new dev.rixsclient.common.ui.EmoteWheelScreen(
                                                this, emotes())));
        modules.register(emotes);
        this.theme = new dev.rixsclient.common.modules.ThemeModule();
        modules.register(theme);
        this.cosmetics = new dev.rixsclient.common.modules.CosmeticsModule(ctx);
        modules.register(cosmetics);
        this.mainMenu =
                new dev.rixsclient.common.module.Module(
                        "mainmenu",
                        dev.rixsclient.common.module.Category.VISUAL,
                        "home",
                        true,
                        false) {};
        modules.register(mainMenu);
        modules.setNotifier(
                (module, error) ->
                        game.notify(
                                lang.t("notify.moduleDisabled", "name", lang.t(module.nameKey()))));
        this.config = new ConfigManager(configDir, modules);
        this.offlineAccounts = new OfflineAccounts(configDir);
        try {
            config.load();
        } catch (IOException | RuntimeException e) {
            game.log(
                    "WARN",
                    "Config do " + RixsClientInfo.NAME + " não carregou, usando o padrão: " + e);
        }
        // O que foi escolhido no Armário do launcher vale para esta sessão.
        this.bridge = LauncherBridge.read(configDir);
        // Só aplica o que mudou no Armário desde a última vez (a escolha feita dentro do jogo
        // vale).
        java.nio.file.Path appliedFile = configDir.resolve("launcher-applied.txt");
        String applied = "";
        try {
            if (java.nio.file.Files.isRegularFile(appliedFile)) {
                applied =
                        new String(
                                java.nio.file.Files.readAllBytes(appliedFile),
                                java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (IOException ignored) {
            // sem arquivo: aplica tudo
        }
        String now = bridge.cape + "|" + bridge.hat + "|" + bridge.wings;
        if (!now.equals(applied)) {
            String[] prev = (applied + "||").split("\\|", -1);
            if (bridge.cape != null && !bridge.cape.equals(prev[0])) {
                cosmetics.setCape(bridge.cape);
            }
            if (bridge.hat != null && !bridge.hat.equals(prev[1])) {
                cosmetics.setHat(bridge.hat);
            }
            if (bridge.wings != null && !bridge.wings.equals(prev[2])) {
                cosmetics.setWings(bridge.wings);
            }
            try {
                java.nio.file.Files.createDirectories(configDir);
                java.nio.file.Files.write(
                        appliedFile, now.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (IOException ignored) {
                // sem disco: aplica de novo na próxima vez
            }
        }
        // Regras por servidor e status para o launcher (Fase 6).
        modules.bus()
                .register(
                        this,
                        Events.ClientTick.class,
                        e -> {
                            if (e.pre) {
                                watchServer();
                            }
                        });
        // /rixsbench (Fase 7).
        Benchmark bench =
                new Benchmark(game, configDir.resolve("bench"), System::nanoTime, () -> lang);
        modules.bus().register(this, Events.ChatSend.class, bench::onChat);
        modules.bus().register(this, Events.RenderHud.class, e -> bench.onFrame());
        // Menu no Right Shift e HUD.
        modules.bus()
                .register(
                        this,
                        Events.KeyInput.class,
                        e -> {
                            if (e.pressed && !e.inGui && e.key == MENU_KEY) {
                                openMenu();
                            }
                        });
        modules.bus()
                .register(
                        this,
                        Events.RenderHud.class,
                        e -> HudRenderer.renderAll(modules, e.renderer, e.width, e.height, false));
        game.log(
                "INFO",
                RixsClientInfo.NAME
                        + " pronto com "
                        + modules.all().size()
                        + " módulos ("
                        + lang.locale()
                        + ")");
    }

    private final dev.rixsclient.common.modules.CosmeticsModule cosmetics;
    private final dev.rixsclient.common.modules.ThemeModule theme;

    public dev.rixsclient.common.modules.ThemeModule theme() {
        return theme;
    }

    private final dev.rixsclient.common.module.Module mainMenu;
    private final LauncherBridge bridge;
    private final OfflineAccounts offlineAccounts;
    private final dev.rixsclient.common.modules.EmoteModule emotes;

    public dev.rixsclient.common.modules.EmoteModule emotes() {
        return emotes;
    }

    public OfflineAccounts offlineAccounts() {
        return offlineAccounts;
    }

    public dev.rixsclient.common.modules.CosmeticsModule cosmetics() {
        return cosmetics;
    }

    /** Usar o menu principal do Rixs Client no lugar do do Minecraft? */
    public boolean customMainMenu() {
        return mainMenu.isEnabled();
    }

    public void disableCustomMainMenu() {
        mainMenu.setEnabled(false);
        save();
    }

    public LauncherBridge launcher() {
        return bridge;
    }

    private final ServerRules rules = ServerRules.bundled();
    private final IpcClient ipc = new IpcClient();
    private final java.util.Set<String> blocked = new java.util.HashSet<>();
    private final java.util.Set<String> suspended = new java.util.HashSet<>();
    private String lastState = "";

    /** Liga o IPC com o launcher (variáveis de ambiente passadas pelo launcher). */
    public void startIpc(String path, String secret, String clientVersion, String mcVersion) {
        ipc.start(path, secret, clientVersion, mcVersion);
    }

    public IpcClient ipc() {
        return ipc;
    }

    /** O módulo está proibido no servidor atual? */
    public boolean isBlocked(String moduleId) {
        return blocked.contains(moduleId);
    }

    /** Aplica as regras do servidor ao entrar e desfaz ao sair. Também avisa o launcher. */
    private void watchServer() {
        String server = game.inWorld() ? game.serverAddress() : null;
        String state =
                !game.inWorld() ? "menu" : server == null ? "singleplayer" : "server:" + server;
        if (state.equals(lastState)) {
            return;
        }
        lastState = state;
        ipc.sendStatus(state.startsWith("server:") ? "server" : state, server);
        // Saiu: religa o que tinha sido desligado pelas regras.
        for (String id : suspended) {
            dev.rixsclient.common.module.Module m = modules.get(id);
            if (m != null) {
                m.setEnabled(true);
            }
        }
        suspended.clear();
        blocked.clear();
        ServerRules.Rule rule = rules.match(server);
        if (rule == null) {
            return;
        }
        for (String id : rule.disabledModules) {
            dev.rixsclient.common.module.Module m = modules.get(id);
            if (m == null || !m.serverSensitive()) {
                continue;
            }
            blocked.add(id);
            if (m.isEnabled()) {
                m.setEnabled(false);
                suspended.add(id);
                game.notify(lang.t("notify.blockedOnServer", "name", lang.t(m.nameKey())));
            }
        }
    }

    public ModuleManager modules() {
        return modules;
    }

    public ConfigManager config() {
        return config;
    }

    public Lang lang() {
        return lang;
    }

    public Game game() {
        return game;
    }

    /** Recarrega as traduções (o jogador trocou o idioma do jogo). */
    public void reloadLanguage() {
        lang = Lang.load(Lang.fromGameLanguage(game.language()));
    }

    public void openMenu() {
        openScreen.accept(new ModMenuScreen(this));
    }

    /** Salva a config sem deixar um erro de disco derrubar o jogo. */
    public void save() {
        // Módulos desligados pelas regras do servidor são salvos como estavam antes.
        for (String id : suspended) {
            modules.get(id).setEnabled(true);
        }
        try {
            config.save();
        } catch (IOException e) {
            game.log("WARN", "Não foi possível salvar a config: " + e);
        } finally {
            for (String id : suspended) {
                modules.get(id).setEnabled(false);
            }
        }
    }
}
