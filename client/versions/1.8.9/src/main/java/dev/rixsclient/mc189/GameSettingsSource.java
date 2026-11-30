package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.ui.GameSettingsScreen;
import dev.rixsclient.common.ui.GameSettingsScreen.Category;
import dev.rixsclient.common.ui.GameSettingsScreen.Cycle;
import dev.rixsclient.common.ui.GameSettingsScreen.Entry;
import dev.rixsclient.common.ui.GameSettingsScreen.Link;
import dev.rixsclient.common.ui.GameSettingsScreen.Slider;
import dev.rixsclient.common.ui.GameSettingsScreen.Toggle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ResourcePackScreen;
import net.minecraft.client.gui.screen.SettingsScreen;
import net.minecraft.client.gui.screen.VideoOptionsScreen;
import net.minecraft.client.gui.screen.options.ControlsOptionsScreen;
import net.minecraft.client.gui.screen.options.LanguageOptionsScreen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GameOptions.Option;
import net.minecraft.client.render.entity.PlayerModelPart;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.sound.SoundCategory;

/** Liga a tela de configurações da Rixs às opções do Minecraft 1.8.9 (e às que o OptiFine põe). */
public final class GameSettingsSource implements GameSettingsScreen.Source {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final RixsCore core;
    private final Runnable back;

    private GameSettingsSource(RixsCore core, Runnable back) {
        this.core = core;
        this.back = back;
    }

    /** A tela pronta para abrir; {@code back} volta para onde estava. */
    public static RixsScreen screen(RixsCore core, Runnable back) {
        return new RixsScreen(
                core, new GameSettingsScreen(core, new GameSettingsSource(core, back)));
    }

    private GameOptions o() {
        return mc.options;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    /** Opção pelo nome (as do OptiFine só existem com ele instalado). */
    private static Option opt(String name) {
        try {
            return Option.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String value(Option op) {
        String msg = o().getValueMessage(op);
        if (msg == null) {
            return "";
        }
        int i = msg.indexOf(": ");
        String v = (i >= 0 ? msg.substring(i + 2) : msg).replaceAll("§.", "").trim();
        // O OptiFine em português chama o VSync de "SV".
        return v.equals("SV") ? "VSync" : v;
    }

    /** Opções do OptiFine que são só ligado/desligado (viram interruptor). */
    private static final java.util.Set<String> OF_SWITCHES =
            new java.util.HashSet<>(
                    java.util.Arrays.asList(
                            "DYNAMIC_FOV",
                            "FAST_RENDER",
                            "FAST_MATH",
                            "SMOOTH_FPS",
                            "RENDER_REGIONS",
                            "LAZY_CHUNK_LOADING",
                            "SKY",
                            "STARS",
                            "SUN_MOON",
                            "CLEAR_WATER",
                            "SMOOTH_BIOMES",
                            "CUSTOM_SKY",
                            "NATURAL_TEXTURES",
                            "SWAMP_COLORS",
                            "BETTER_SNOW"));

    private boolean isOn(Option op) {
        String v = value(op).toLowerCase(java.util.Locale.ROOT);
        return !(v.equals("off") || v.equals("desligado") || v.equals("não") || v.equals("nao"));
    }

    /** Linha certa para a opção: slider, interruptor ou seletor. */
    private Entry entry(Option op) {
        String label = I18n.translate(op.getName()).replaceAll("§.", "");
        if (op.isNumeric()) {
            return new Slider(
                    () -> label,
                    () -> op.getRatio(o().getIntValue(op)),
                    f -> o().setValue(op, op.getValue((float) f)),
                    () -> value(op));
        }
        Runnable next =
                () -> {
                    o().getBooleanValue(op, 1);
                    if (op == Option.GUI_SCALE) {
                        mc.setScreen(mc.currentScreen);
                    }
                };
        if (OF_SWITCHES.contains(op.name())) {
            return new Toggle(() -> label, () -> isOn(op), next);
        }
        if (op.isBooleanToggle()) {
            return new Toggle(() -> label, () -> o().getIntVideoOptions(op), next);
        }
        return new Cycle(() -> label, () -> value(op), next);
    }

    /** Opções do jogo (constantes) ou do OptiFine (nome, só se existir). */
    private void add(Category c, Object... items) {
        for (Object n : items) {
            Option op = n instanceof Option ? (Option) n : opt((String) n);
            if (op != null) {
                c.add(entry(op));
            }
        }
    }

    private void open(net.minecraft.client.gui.screen.Screen s) {
        mc.setScreen(s);
    }

    @Override
    public List<Category> categories() {
        List<Category> out = new ArrayList<>();
        net.minecraft.client.gui.screen.Screen here = mc.currentScreen;

        Category geral = new Category(t("gameSettings.general"), "general");
        add(
                geral,
                Option.FIELD_OF_VIEW,
                Option.BRIGHTNESS,
                Option.GUI_SCALE,
                Option.VIEW_BOBBING,
                "DYNAMIC_FOV");
        geral.add(
                new Link(
                        () -> I18n.translate("options.language"),
                        () ->
                                open(
                                        new LanguageOptionsScreen(
                                                mc.currentScreen, o(), mc.getLanguageManager()))));
        geral.add(
                new Link(
                        () -> I18n.translate("options.resourcepack"),
                        () -> open(new ResourcePackScreen(mc.currentScreen))));
        out.add(geral);

        Category video = new Category(t("gameSettings.video"), "visual");
        add(
                video,
                Option.GRAPHICS,
                Option.RENDER_DISTANCE,
                Option.MAX_FPS,
                Option.ENABLE_VSYNC,
                Option.AMBIENT_OCCLUSION,
                Option.SHOW_CLOUDS,
                Option.PARTICLES,
                Option.ENTITY_SHADOWS,
                Option.USE_VBO,
                Option.USE_FULLSCREEN,
                "FAST_RENDER",
                "FAST_MATH",
                "SMOOTH_FPS",
                "DYNAMIC_LIGHTS",
                "CHUNK_UPDATES",
                "RENDER_REGIONS",
                "LAZY_CHUNK_LOADING");
        video.add(
                new Link(
                        () -> t("gameSettings.fullVideo"),
                        () -> open(new VideoOptionsScreen(mc.currentScreen, o()))));
        out.add(video);

        Category detalhes = new Category(t("gameSettings.details"), "world");
        add(
                detalhes,
                "FOG_FANCY",
                "CLOUDS",
                "TREES",
                "SKY",
                "STARS",
                "SUN_MOON",
                "VIGNETTE",
                "CLEAR_WATER",
                "BETTER_GRASS",
                "BETTER_SNOW",
                "DROPPED_ITEMS",
                "SWAMP_COLORS",
                "SMOOTH_BIOMES",
                "CUSTOM_SKY",
                "CONNECTED_TEXTURES",
                "NATURAL_TEXTURES",
                "ANIMATED_WATER",
                "ANIMATED_LAVA",
                "ANIMATED_FIRE",
                "ANIMATED_PORTAL");
        if (!detalhes.isEmptyForAdapter()) {
            out.add(detalhes);
        }

        Category audio = new Category(t("gameSettings.audio"), "time");
        for (SoundCategory sc : SoundCategory.values()) {
            audio.add(
                    new Slider(
                            () -> I18n.translate("soundCategory." + sc.getName()),
                            () -> o().getSoundVolume(sc),
                            f -> o().setSoundVolume(sc, (float) f),
                            () -> {
                                float v = o().getSoundVolume(sc);
                                return v <= 0
                                        ? I18n.translate("options.off")
                                        : (int) (v * 100) + "%";
                            }));
        }
        out.add(audio);

        Category controles = new Category(t("gameSettings.controls"), "keys");
        add(controles, Option.SENSITIVITY, Option.INVERT_MOUSE, Option.TOUCHSCREEN);
        controles.add(
                new Link(
                        () -> t("gameSettings.keybinds"),
                        () -> open(new ControlsOptionsScreen(mc.currentScreen, o()))));
        out.add(controles);

        Category chat = new Category(t("gameSettings.chat"), "chat");
        add(
                chat,
                Option.CHAT_VISIBILITY,
                Option.CHAT_COLOR,
                Option.CHAT_LINKS,
                Option.CHAT_LINKS_PROMPT,
                Option.CHAT_OPACITY,
                Option.CHAT_SCALE,
                Option.CHAT_WIDTH,
                Option.CHAT_HEIGHT_FOCUSED,
                Option.CHAT_HEIGHT_UNFOCUSED,
                Option.REDUCED_DEBUG_INFO);
        out.add(chat);

        Category skin = new Category(t("gameSettings.skin"), "skin");
        for (PlayerModelPart part : PlayerModelPart.values()) {
            skin.add(
                    new Toggle(
                            () -> part.getOptionName().asUnformattedString(),
                            () -> o().getEnabledPlayerModelParts().contains(part),
                            () -> o().togglePlayerModelPart(part)));
        }
        out.add(skin);

        Category outros = new Category(t("gameSettings.other"), "folder");
        outros.add(
                new Link(
                        () -> t("gameSettings.classic"),
                        () -> {
                            open(new SettingsScreen(mc.currentScreen, o()));
                        }));
        out.add(outros);
        return out;
    }

    @Override
    public boolean inWorld() {
        return mc.world != null;
    }

    @Override
    public void save() {
        o().save();
    }

    @Override
    public void back() {
        back.run();
    }
}
