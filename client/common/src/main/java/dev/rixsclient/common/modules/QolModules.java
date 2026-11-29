package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.ColorSetting;
import dev.rixsclient.common.setting.KeybindSetting;
import dev.rixsclient.common.setting.ListSetting;
import dev.rixsclient.common.setting.ModeSetting;
import dev.rixsclient.common.setting.TextSetting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Mais mods de PvP e qualidade de vida. A parte que desenha fica no adaptador da versão. */
public final class QolModules {
    private QolModules() {}

    public static List<Module> create(ModuleContext ctx) {
        List<Module> out = new ArrayList<>();
        out.add(new Freelook());
        out.add(new Hitboxes());
        out.add(new Waypoints(ctx));
        out.add(new Durability());
        out.add(new Streamer());
        out.add(new PingTab());
        out.add(new BossBar());
        out.add(new NoHurtCam());
        out.add(new FovChanger());
        out.add(new HitColor());
        out.add(new ItemPhysics());
        out.add(new MotionBlur());
        out.add(new MenuBlur());
        out.add(new Particles());
        out.add(new ShinyPots());
        out.add(new OldAnimations());
        out.add(new AutoText(ctx));
        out.add(new GlintColor());
        return out;
    }

    /** Segure a tecla para olhar em volta sem virar o personagem. */
    public static final class Freelook extends Module {
        private final KeybindSetting key = setting(new KeybindSetting("key", 56)); // Alt esq.
        private final ModeSetting mode = setting(new ModeSetting("mode", "hold", "hold", "toggle"));
        private boolean active;
        private float camYaw;
        private float camPitch;
        private int savedPerspective;

        Freelook() {
            super("freelook", Category.CAMERA, "eye", false, true);
        }

        public boolean active() {
            return active;
        }

        public float yaw() {
            return camYaw;
        }

        public float pitch() {
            return camPitch;
        }

        /** Movimento do mouse enquanto ativo (graus, como o jogo calcula). */
        public void turn(float dYaw, float dPitch) {
            camYaw += dYaw;
            camPitch = Math.max(-90, Math.min(90, camPitch + dPitch));
        }

        private void start() {
            active = true;
            camYaw = game.yaw();
            camPitch = game.pitch();
            savedPerspective = game.perspective();
            game.setPerspective(1);
        }

        private void stop() {
            if (active) {
                active = false;
                game.setPerspective(savedPerspective);
            }
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.KeyInput.class,
                    e -> {
                        if (e.key != key.get() || !key.isBound()) {
                            return;
                        }
                        if (mode.is("toggle")) {
                            if (e.pressed && !e.inGui) {
                                if (active) {
                                    stop();
                                } else {
                                    start();
                                }
                            }
                        } else if (e.pressed && !e.inGui && !active) {
                            start();
                        } else if (!e.pressed) {
                            stop();
                        }
                    });
            on(Events.WorldLeave.class, e -> stop());
        }

        @Override
        protected void onDisable() {
            if (game != null) {
                stop();
            }
        }
    }

    /** Hitboxes das entidades (o mesmo do F3+B). */
    public static final class Hitboxes extends Module {
        Hitboxes() {
            super("hitboxes", Category.PVP, "box", false, true);
        }
    }

    /** Pontos marcados no mundo, com nome e distância; marca sozinho onde você morreu. */
    public static final class Waypoints extends Module {
        private final KeybindSetting addKey = setting(new KeybindSetting("addKey", 48)); // B
        private final ColorSetting color = setting(new ColorSetting("color", 0xFFFF2D55));
        private final ListSetting list =
                setting(new ListSetting("points", Collections.<String>emptyList()));
        private final ModuleContext ctx;
        private boolean wasDead;

        Waypoints(ModuleContext ctx) {
            super("waypoints", Category.UTILITY, "flag", false, true);
            this.ctx = ctx;
        }

        /** Um ponto marcado. */
        public static final class Point {
            public final String world;
            public final String name;
            public final int x;
            public final int y;
            public final int z;

            Point(String world, String name, int x, int y, int z) {
                this.world = world;
                this.name = name;
                this.x = x;
                this.y = y;
                this.z = z;
            }

            String encode() {
                return world.replace("|", "")
                        + "|"
                        + name.replace("|", "")
                        + "|"
                        + x
                        + "|"
                        + y
                        + "|"
                        + z;
            }

            static Point decode(String s) {
                String[] p = s.split("\\|");
                if (p.length != 5) {
                    return null;
                }
                try {
                    return new Point(
                            p[0],
                            p[1],
                            Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]),
                            Integer.parseInt(p[4]));
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }

        public int argb(long now) {
            return color.argb(now, 0);
        }

        /** Pontos do mundo atual. */
        public List<Point> here() {
            List<Point> out = new ArrayList<>();
            String world = game == null ? null : game.worldKey();
            if (world == null) {
                return out;
            }
            for (String s : list.get()) {
                Point p = Point.decode(s);
                if (p != null && p.world.equals(world)) {
                    out.add(p);
                }
            }
            return out;
        }

        public void add(String name) {
            String world = game.worldKey();
            if (world == null) {
                return;
            }
            List<String> l = new ArrayList<>(list.get());
            l.add(
                    new Point(
                                    world,
                                    name,
                                    (int) Math.floor(game.x()),
                                    (int) Math.floor(game.y()),
                                    (int) Math.floor(game.z()))
                            .encode());
            // No máximo 50 pontos (os mais antigos saem).
            while (l.size() > 50) {
                l.remove(0);
            }
            list.set(l);
            game.notify(ctx.t("module.waypoints.added", "name", name));
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.KeyInput.class,
                    e -> {
                        if (e.pressed && !e.inGui && addKey.isBound() && e.key == addKey.get()) {
                            add(ctx.t("module.waypoints.point", "n", here().size() + 1));
                        }
                    });
            on(
                    Events.ClientTick.class,
                    e -> {
                        if (!e.pre || game == null || !game.inWorld()) {
                            return;
                        }
                        boolean dead = game.dead();
                        if (dead && !wasDead) {
                            add(ctx.t("module.waypoints.death"));
                        }
                        wasDead = dead;
                    });
        }
    }

    /** Durabilidade em número ou % sobre os itens da hotbar. */
    public static final class Durability extends Module {
        private final ModeSetting mode =
                setting(new ModeSetting("mode", "percent", "percent", "number"));

        Durability() {
            super("durability", Category.HUD, "shield", false, false);
        }

        /** Texto para um item (nulo se não tem durabilidade). */
        public String text(int damage, int max) {
            if (max <= 0) {
                return null;
            }
            int left = max - damage;
            return mode.is("number") ? String.valueOf(left) : Math.round(left * 100f / max) + "%";
        }

        /** Cor de verde (cheio) a vermelho (quebrando). */
        public static int color(int damage, int max) {
            float f = max <= 0 ? 1 : (max - damage) / (float) max;
            int r = (int) (255 * Math.min(1, 2 * (1 - f)));
            int g = (int) (255 * Math.min(1, 2 * f));
            return 0xFF000000 | (r << 16) | (g << 8) | 0x40;
        }
    }

    /** Modo streamer: esconde o IP do servidor e as coordenadas e troca o seu nick no chat. */
    public static final class Streamer extends Module {
        private final TextSetting alias = setting(new TextSetting("alias", "Você", 16));
        private static Streamer instance;

        Streamer() {
            super("streamer", Category.UTILITY, "eye-off", false, false);
            instance = this;
        }

        /** Algum modo streamer ligado? */
        public static boolean on() {
            return instance != null && instance.isEnabled();
        }

        public static String alias() {
            return instance == null ? "" : instance.alias.get();
        }

        /** Troca o nick (inteiro, sem diferenciar maiúsculas) pelo apelido. */
        public static String hideName(String text, String nick) {
            if (!on() || nick == null || nick.isEmpty() || text == null) {
                return text;
            }
            return text.replaceAll(
                    "(?i)(?<![A-Za-z0-9_])"
                            + java.util.regex.Pattern.quote(nick)
                            + "(?![A-Za-z0-9_])",
                    java.util.regex.Matcher.quoteReplacement(alias()));
        }
    }

    /** Ping em milissegundos no Tab (no lugar das barrinhas). */
    public static final class PingTab extends Module {
        PingTab() {
            super("pingtab", Category.HUD, "signal", false, false);
        }

        public static int color(int ms) {
            return ms < 80
                    ? 0xFF3DDC84
                    : ms < 160 ? 0xFFFFD60A : ms < 300 ? 0xFFFF9F0A : 0xFFFF453A;
        }
    }

    /** Barra de vida de chefes: esconder, mover e redimensionar. */
    public static final class BossBar extends Module {
        private final dev.rixsclient.common.setting.BooleanSetting hide =
                setting(new dev.rixsclient.common.setting.BooleanSetting("hide", false));
        private final dev.rixsclient.common.setting.NumberSetting scale =
                setting(
                        new dev.rixsclient.common.setting.NumberSetting(
                                "scale", 1, 0.5, 2, 0.05, "x"));
        private final dev.rixsclient.common.setting.NumberSetting offsetX =
                setting(
                        new dev.rixsclient.common.setting.NumberSetting(
                                "offsetX", 0, -300, 300, 1, ""));
        private final dev.rixsclient.common.setting.NumberSetting offsetY =
                setting(
                        new dev.rixsclient.common.setting.NumberSetting(
                                "offsetY", 0, -10, 200, 1, ""));

        BossBar() {
            super("bossbar", Category.HUD, "eye-off", false, false);
        }

        public boolean hidden() {
            return isEnabled() && hide.on();
        }

        /** {escala, deslocamento X, deslocamento Y}, ou nulo para o padrão. */
        public float[] transform() {
            return isEnabled()
                    ? new float[] {scale.asFloat(), offsetX.asFloat(), offsetY.asFloat()}
                    : null;
        }
    }

    /** A tela não treme quando você toma dano. */
    public static final class NoHurtCam extends Module {
        NoHurtCam() {
            super("nohurtcam", Category.PVP, "shield", false, false);
        }
    }

    /**
     * Campo de visão próprio e, se quiser, sem o "zoom" ao correr, com velocidade ou com o arco.
     */
    public static final class FovChanger extends Module {
        private final dev.rixsclient.common.setting.NumberSetting fov =
                setting(
                        new dev.rixsclient.common.setting.NumberSetting(
                                "fov", 90, 30, 120, 1, "°"));
        private final dev.rixsclient.common.setting.BooleanSetting dynamic =
                setting(new dev.rixsclient.common.setting.BooleanSetting("dynamic", false));

        FovChanger() {
            super("fovchanger", Category.CAMERA, "eye", false, false);
        }

        public float fov() {
            return fov.asFloat();
        }

        /** Manter o "zoom" do jogo ao correr/velocidade/arco? */
        public boolean dynamic() {
            return dynamic.on();
        }
    }

    /** Cor do flash de dano nas entidades. */
    public static final class HitColor extends Module {
        private final ColorSetting color = setting(new ColorSetting("color", 0x4DFF2D55));

        HitColor() {
            super("hitcolor", Category.VISUAL, "flame", false, false);
        }

        public int argb(long now) {
            return color.argb(now, 0);
        }
    }

    /** Itens no chão deitados, sem girar nem flutuar. */
    public static final class ItemPhysics extends Module {
        ItemPhysics() {
            super("itemphysics", Category.VISUAL, "package", false, false);
        }
    }

    /** Borrão de movimento (efeito de rastro na imagem). */
    public static final class MotionBlur extends Module {
        MotionBlur() {
            super("motionblur", Category.VISUAL, "sparkles", false, false);
        }
    }

    /** Desfoca o mundo atrás dos menus e do inventário. */
    public static final class MenuBlur extends Module {
        MenuBlur() {
            super("menublur", Category.VISUAL, "sparkles", false, false);
        }
    }

    /** Multiplica as partículas de crítico e de afiação ao acertar alguém. */
    public static final class Particles extends Module {
        private final dev.rixsclient.common.setting.NumberSetting crit =
                setting(new dev.rixsclient.common.setting.NumberSetting("crit", 2, 1, 10, 1, "x"));
        private final dev.rixsclient.common.setting.BooleanSetting alwaysSharp =
                setting(new dev.rixsclient.common.setting.BooleanSetting("alwaysSharp", false));

        Particles() {
            super("particles", Category.PVP, "sparkles", false, false);
        }

        public int multiplier() {
            return crit.asInt();
        }

        /** Mostrar partículas de afiação em todo golpe (mesmo sem a espada encantada). */
        public boolean alwaysSharp() {
            return alwaysSharp.on();
        }
    }

    /** Poções brilhando no inventário (como itens encantados). */
    public static final class ShinyPots extends Module {
        ShinyPots() {
            super("shinypots", Category.VISUAL, "sparkles", false, false);
        }
    }

    /**
     * Animações da 1.7: bater bloqueando com a espada, comer e usar o arco com o braço balançando.
     */
    public static final class OldAnimations extends Module {
        private final dev.rixsclient.common.setting.BooleanSetting blockHit =
                setting(new dev.rixsclient.common.setting.BooleanSetting("blockHit", true));
        private final dev.rixsclient.common.setting.BooleanSetting eating =
                setting(new dev.rixsclient.common.setting.BooleanSetting("eating", true));
        private final dev.rixsclient.common.setting.BooleanSetting bow =
                setting(new dev.rixsclient.common.setting.BooleanSetting("bow", true));

        OldAnimations() {
            super("oldanimations", Category.PVP, "swords", false, false);
        }

        public boolean blockHit() {
            return isEnabled() && blockHit.on();
        }

        public boolean eating() {
            return isEnabled() && eating.on();
        }

        public boolean bow() {
            return isEnabled() && bow.on();
        }
    }

    /** Mensagens prontas em teclas de atalho (com intervalo mínimo para não virar spam). */
    public static final class AutoText extends Module {
        private final KeybindSetting key1 = setting(new KeybindSetting("key1", 0));
        private final TextSetting text1 = setting(new TextSetting("text1", "gg", 100));
        private final KeybindSetting key2 = setting(new KeybindSetting("key2", 0));
        private final TextSetting text2 = setting(new TextSetting("text2", "/l", 100));
        private final KeybindSetting key3 = setting(new KeybindSetting("key3", 0));
        private final TextSetting text3 = setting(new TextSetting("text3", "", 100));
        private final ModuleContext ctx;
        private long last = Long.MIN_VALUE / 2;

        /** Intervalo mínimo entre duas mensagens automáticas. */
        public static final long COOLDOWN_MS = 2_000;

        AutoText(ModuleContext ctx) {
            super("autotext", Category.UTILITY, "message", false, false);
            this.ctx = ctx;
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.KeyInput.class,
                    e -> {
                        if (!e.pressed || e.inGui || game == null || !game.inWorld()) {
                            return;
                        }
                        String text = null;
                        if (key1.isBound() && e.key == key1.get()) {
                            text = text1.get();
                        } else if (key2.isBound() && e.key == key2.get()) {
                            text = text2.get();
                        } else if (key3.isBound() && e.key == key3.get()) {
                            text = text3.get();
                        }
                        long now = ctx.clock.getAsLong();
                        if (text == null || text.trim().isEmpty() || now - last < COOLDOWN_MS) {
                            return;
                        }
                        last = now;
                        game.sendChatMessage(text.trim());
                    });
        }
    }

    /** Cor do brilho dos itens encantados. */
    public static final class GlintColor extends Module {
        private final ColorSetting color = setting(new ColorSetting("color", 0xFFFF2D55));

        GlintColor() {
            super("glintcolor", Category.VISUAL, "sparkles", false, false);
        }

        public int argb(long now) {
            return color.argb(now, 0);
        }
    }
}
