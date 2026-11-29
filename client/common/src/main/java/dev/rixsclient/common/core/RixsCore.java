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
        modules.setNotifier(
                (module, error) ->
                        game.notify(
                                lang.t("notify.moduleDisabled", "name", lang.t(module.nameKey()))));
        this.config = new ConfigManager(configDir, modules);
        try {
            config.load();
        } catch (IOException | RuntimeException e) {
            game.log(
                    "WARN",
                    "Config do " + RixsClientInfo.NAME + " não carregou, usando o padrão: " + e);
        }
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
        try {
            config.save();
        } catch (IOException e) {
            game.log("WARN", "Não foi possível salvar a config: " + e);
        }
    }
}
