package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.ui.GameSettingsScreen;
import dev.rixsclient.common.ui.GameSettingsScreen.Category;
import dev.rixsclient.common.ui.GameSettingsScreen.Cycle;
import dev.rixsclient.common.ui.GameSettingsScreen.Entry;
import dev.rixsclient.common.ui.GameSettingsScreen.Header;
import dev.rixsclient.common.ui.GameSettingsScreen.Link;
import dev.rixsclient.common.ui.GameSettingsScreen.Preset;
import dev.rixsclient.common.ui.GameSettingsScreen.Presets;
import dev.rixsclient.common.ui.GameSettingsScreen.Slider;
import dev.rixsclient.common.ui.GameSettingsScreen.Toggle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

/**
 * Liga a tela de configurações da Rixs às opções do Minecraft 1.8.9 e às do OptiFine, agrupadas
 * pelo que o jogador quer fazer, com nomes e explicações da Rixs (textos em gs.*).
 */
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

    /** Opção do OptiFine pelo nome (só existe com ele instalado). */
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
        return v.equals("SV") ? "VSync" : v;
    }

    /** Opções do OptiFine que são só ligado/desligado (viram interruptor). */
    private static final Set<String> OF_SWITCHES =
            new HashSet<>(
                    Arrays.asList(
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
                            "CUSTOM_SKY",
                            "NATURAL_TEXTURES",
                            "BETTER_SNOW"));

    private boolean isOn(Option op) {
        String v = value(op).toLowerCase(Locale.ROOT);
        return !(v.equals("off") || v.equals("desligado") || v.equals("não"));
    }

    /**
     * Linha da Rixs para uma opção: nome e explicação vêm de gs.{id} e gs.{id}.d; o controle
     * (slider, interruptor ou seletor) vem do tipo da opção. Nulo se a opção não existir.
     */
    private Entry entry(String id, Object which) {
        Option op = which instanceof Option ? (Option) which : opt((String) which);
        if (op == null) {
            return null;
        }
        String key = "gs." + id;
        Entry e;
        if (op.isNumeric()) {
            e =
                    new Slider(
                            () -> t(key),
                            () -> op.getRatio(o().getIntValue(op)),
                            f -> o().setValue(op, op.getValue((float) f)),
                            () -> value(op));
        } else {
            Runnable next =
                    () -> {
                        o().getBooleanValue(op, 1);
                        if (op == Option.GUI_SCALE) {
                            mc.setScreen(mc.currentScreen);
                        }
                    };
            if (OF_SWITCHES.contains(op.name())) {
                e = new Toggle(() -> t(key), () -> isOn(op), next);
            } else if (op.isBooleanToggle()) {
                e = new Toggle(() -> t(key), () -> o().getIntVideoOptions(op), next);
            } else {
                e = new Cycle(() -> t(key), () -> value(op), next);
            }
        }
        return e.desc(() -> t(key + ".d"));
    }

    /** Adiciona pares (id, opção); pula as que não existem. */
    private void add(Category c, Object... pairs) {
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            Entry e = entry((String) pairs[i], pairs[i + 1]);
            if (e != null) {
                c.add(e);
            }
        }
    }

    private Header header(String id) {
        return new Header(() -> t("gs.h." + id));
    }

    private Link link(String id, Runnable open) {
        Link l = new Link(() -> t("gs." + id), open);
        l.desc(() -> t("gs." + id + ".d"));
        return l;
    }

    // ---------------------------------------------------------------- predefinições

    /** Campos de vídeo de cada predefinição (Máximo FPS, Equilibrado, Qualidade). */
    private static final int[][] PRESETS = {
        // viewDistance, fancyGraphics, ao, particle, cloudMode, entityShadows, vsync, maxFramerate
        {6, 0, 0, 2, 0, 0, 0, 260},
        {10, 0, 1, 1, 1, 1, 0, 260},
        {12, 1, 2, 0, 2, 1, 0, 260},
    };

    private static final String[] KEYS = {
        "viewDistance",
        "fancyGraphics",
        "ao",
        "particle",
        "cloudMode",
        "entityShadows",
        "vsync",
        "maxFramerate"
    };

    private void applyPreset(int i) {
        Map<String, Integer> v = new HashMap<>();
        for (int k = 0; k < KEYS.length; k++) {
            v.put(KEYS[k], PRESETS[i][k]);
        }
        core.game().applyVideo(v);
        // OptiFine: otimizações ligadas em todas; luzes dinâmicas só na qualidade.
        setOf("ofFastRender", true);
        setOf("ofFastMath", true);
        setOf("ofRenderRegions", true);
        setOf("ofSmoothFps", false);
        setOfInt("ofDynamicLights", i == 2 ? 2 : 3);
        o().save();
        if (mc.worldRenderer != null) {
            mc.worldRenderer.reload();
        }
    }

    private int currentPreset() {
        Map<String, Integer> now = core.game().videoSettings();
        for (int i = 0; i < PRESETS.length; i++) {
            boolean same = true;
            for (int k = 0; k < 6; k++) {
                Integer n = now.get(KEYS[k]);
                if (n == null || n != PRESETS[i][k]) {
                    same = false;
                    break;
                }
            }
            if (same) {
                return i;
            }
        }
        return -1;
    }

    private void setOf(String field, boolean value) {
        try {
            Field f = GameOptions.class.getField(field);
            f.setBoolean(o(), value);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Sem OptiFine.
        }
    }

    private void setOfInt(String field, int value) {
        try {
            Field f = GameOptions.class.getField(field);
            f.setInt(o(), value);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Sem OptiFine.
        }
    }

    // ---------------------------------------------------------------- categorias

    @Override
    public List<Category> categories() {
        List<Category> out = new ArrayList<>();
        boolean optifine = opt("FAST_RENDER") != null;

        Category perf = new Category(t("gs.cat.performance"), "performance");
        List<Preset> presets = new ArrayList<>();
        String[] names = {"maxfps", "balanced", "quality"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            presets.add(
                    new Preset(
                            () -> t("gs.preset." + names[idx]),
                            () -> t("gs.preset." + names[idx] + ".d"),
                            () -> applyPreset(idx)));
        }
        perf.add(new Presets(presets, this::currentPreset));
        perf.add(header("essential"));
        add(
                perf,
                "renderDistance",
                Option.RENDER_DISTANCE,
                "maxFps",
                Option.MAX_FPS,
                "vsync",
                Option.ENABLE_VSYNC);
        if (optifine) {
            perf.add(header("optimizations"));
        }
        add(
                perf,
                "fastRender",
                "FAST_RENDER",
                "fastMath",
                "FAST_MATH",
                "renderRegions",
                "RENDER_REGIONS",
                "lazyChunks",
                "LAZY_CHUNK_LOADING",
                "smoothFps",
                "SMOOTH_FPS",
                "chunkUpdates",
                "CHUNK_UPDATES",
                "vbo",
                Option.USE_VBO);
        out.add(perf);

        Category gfx = new Category(t("gs.cat.graphics"), "visual");
        gfx.add(header("quality"));
        add(
                gfx,
                "graphics",
                Option.GRAPHICS,
                "smoothLighting",
                Option.AMBIENT_OCCLUSION,
                "shadows",
                Option.ENTITY_SHADOWS,
                "particles",
                Option.PARTICLES,
                "dynamicLights",
                "DYNAMIC_LIGHTS");
        gfx.add(header("world"));
        add(gfx, "clouds", optifine ? "CLOUDS" : Option.SHOW_CLOUDS);
        add(
                gfx,
                "fog",
                "FOG_FANCY",
                "trees",
                "TREES",
                "clearWater",
                "CLEAR_WATER",
                "betterGrass",
                "BETTER_GRASS",
                "betterSnow",
                "BETTER_SNOW",
                "droppedItems",
                "DROPPED_ITEMS");
        if (optifine) {
            gfx.add(header("sky"));
            add(
                    gfx,
                    "sky",
                    "SKY",
                    "stars",
                    "STARS",
                    "sunMoon",
                    "SUN_MOON",
                    "customSky",
                    "CUSTOM_SKY");
            gfx.add(header("textures"));
            add(
                    gfx,
                    "connected",
                    "CONNECTED_TEXTURES",
                    "natural",
                    "NATURAL_TEXTURES",
                    "animWater",
                    "ANIMATED_WATER",
                    "animLava",
                    "ANIMATED_LAVA",
                    "animFire",
                    "ANIMATED_FIRE");
            gfx.add(
                    link(
                            "fullVideo",
                            () -> mc.setScreen(new VideoOptionsScreen(mc.currentScreen, o()))));
        }
        out.add(gfx);

        Category screen = new Category(t("gs.cat.screen"), "fov");
        add(
                screen,
                "fov",
                Option.FIELD_OF_VIEW,
                "dynamicFov",
                "DYNAMIC_FOV",
                "bobbing",
                Option.VIEW_BOBBING,
                "brightness",
                Option.BRIGHTNESS,
                "guiScale",
                Option.GUI_SCALE,
                "fullscreen",
                Option.USE_FULLSCREEN);
        out.add(screen);

        Category sound = new Category(t("gs.cat.sound"), "time");
        for (SoundCategory sc : SoundCategory.values()) {
            if (sc == SoundCategory.RECORDS) {
                continue;
            }
            Slider s =
                    new Slider(
                            () -> I18n.translate("soundCategory." + sc.getName()),
                            () -> o().getSoundVolume(sc),
                            f -> o().setSoundVolume(sc, (float) f),
                            () -> {
                                float v = o().getSoundVolume(sc);
                                return v <= 0 ? t("gs.off") : (int) (v * 100) + "%";
                            });
            if (sc == SoundCategory.MASTER) {
                s.desc(() -> t("gs.master.d"));
                sound.add(s);
                sound.add(header("byType"));
            } else {
                sound.add(s);
            }
        }
        out.add(sound);

        Category controls = new Category(t("gs.cat.controls"), "keys");
        add(controls, "sensitivity", Option.SENSITIVITY, "invertMouse", Option.INVERT_MOUSE);
        controls.add(
                link(
                        "keybinds",
                        () -> mc.setScreen(new ControlsOptionsScreen(mc.currentScreen, o()))));
        out.add(controls);

        Category chat = new Category(t("gs.cat.chat"), "chat");
        add(
                chat,
                "chatVisibility",
                Option.CHAT_VISIBILITY,
                "chatColors",
                Option.CHAT_COLOR,
                "chatLinks",
                Option.CHAT_LINKS,
                "chatLinksPrompt",
                Option.CHAT_LINKS_PROMPT,
                "chatOpacity",
                Option.CHAT_OPACITY,
                "chatScale",
                Option.CHAT_SCALE,
                "chatWidth",
                Option.CHAT_WIDTH,
                "chatHeightFocused",
                Option.CHAT_HEIGHT_FOCUSED,
                "chatHeightUnfocused",
                Option.CHAT_HEIGHT_UNFOCUSED);
        out.add(chat);

        Category skin = new Category(t("gs.cat.skin"), "skin");
        for (PlayerModelPart part : PlayerModelPart.values()) {
            skin.add(
                    new Toggle(
                            () -> part.getOptionName().asUnformattedString(),
                            () -> o().getEnabledPlayerModelParts().contains(part),
                            () -> o().togglePlayerModelPart(part)));
        }
        out.add(skin);

        Category general = new Category(t("gs.cat.general"), "general");
        general.add(
                link(
                        "language",
                        () ->
                                mc.setScreen(
                                        new LanguageOptionsScreen(
                                                mc.currentScreen, o(), mc.getLanguageManager()))));
        general.add(
                link(
                        "resourcePacks",
                        () -> mc.setScreen(new ResourcePackScreen(mc.currentScreen))));
        add(general, "reducedDebug", Option.REDUCED_DEBUG_INFO);
        general.add(link("classic", () -> mc.setScreen(new SettingsScreen(mc.currentScreen, o()))));
        out.add(general);
        return out;
    }

    @Override
    public boolean inWorld() {
        return mc.world != null;
    }

    @Override
    public int fps() {
        return core.game().fps();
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
