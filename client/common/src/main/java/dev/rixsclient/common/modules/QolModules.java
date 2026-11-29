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
        out.add(new FixedFov());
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

    /** Esconde a barra de vida de chefes (Wither, Dragão e as de servidores). */
    public static final class BossBar extends Module {
        BossBar() {
            super("bossbar", Category.HUD, "eye-off", false, false);
        }
    }

    /** A tela não treme quando você toma dano. */
    public static final class NoHurtCam extends Module {
        NoHurtCam() {
            super("nohurtcam", Category.PVP, "shield", false, false);
        }
    }

    /** O FOV não muda ao correr, com velocidade ou com o arco. */
    public static final class FixedFov extends Module {
        FixedFov() {
            super("fixedfov", Category.CAMERA, "eye", false, false);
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
