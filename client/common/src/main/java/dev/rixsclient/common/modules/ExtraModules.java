package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.KeybindSetting;
import dev.rixsclient.common.setting.ModeSetting;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Módulos de HUD e qualidade de vida da Fase 6. Todos só mostram informação ou seguram teclas. */
public final class ExtraModules {
    private ExtraModules() {}

    /** Todos os módulos desta classe, na ordem do menu. */
    public static List<Module> create(ModuleContext ctx) {
        List<Module> out = new ArrayList<>();
        out.add(new Compass(ctx));
        out.add(new Clock(ctx));
        out.add(new Server(ctx));
        out.add(new Memory(ctx));
        out.add(new ItemCounter(ctx));
        out.add(new Combo(ctx));
        out.add(new Reach(ctx));
        out.add(new Speed(ctx));
        out.add(new PackDisplay(ctx));
        out.add(new Saturation(ctx));
        out.add(new Stopwatch(ctx));
        out.add(new ToggleSneak(ctx));
        out.add(new Fullbright(ctx));
        return out;
    }

    /** Barra de bússola com graus. */
    public static final class Compass extends SimpleHud {
        private final ModuleContext ctx;

        Compass(ModuleContext ctx) {
            super("compass", "compass", ctx, Anchor.TOP_CENTER, 0, 4, false);
            this.ctx = ctx;
        }

        /** Graus de 0 a 359 (0 = sul, como no Minecraft). */
        public static int degrees(float yaw) {
            return Math.floorMod(Math.round(yaw), 360);
        }

        @Override
        protected List<String> lines() {
            float yaw = game.yaw();
            return one(ctx.t(CoordinatesModule.directionKey(yaw)) + "  " + degrees(yaw) + "°");
        }

        @Override
        protected List<String> preview() {
            return one(ctx.t("direction.north") + "  180°");
        }
    }

    /** Hora real e tempo de sessão. */
    public static final class Clock extends SimpleHud {
        private final ModeSetting format = setting(new ModeSetting("format", "24h", "24h", "12h"));
        private final BooleanSetting session = setting(new BooleanSetting("session", true));
        private final long start;
        private final ModuleContext ctx;

        Clock(ModuleContext ctx) {
            super("clock", "clock", ctx, Anchor.TOP_RIGHT, -4, 4, false);
            this.ctx = ctx;
            this.start = ctx.clock.getAsLong();
        }

        @Override
        protected boolean visible() {
            return true;
        }

        @Override
        protected List<String> lines() {
            List<String> l = new ArrayList<>();
            l.add(
                    new SimpleDateFormat(format.is("12h") ? "hh:mm a" : "HH:mm", Locale.ROOT)
                            .format(new Date(ctx.clock.getAsLong())));
            if (session.on()) {
                long m = (ctx.clock.getAsLong() - start) / 60000;
                l.add(
                        ctx.t(
                                "module.clock.sessionTime",
                                "time",
                                String.format(Locale.ROOT, "%d:%02d", m / 60, m % 60)));
            }
            return l;
        }

        @Override
        protected List<String> preview() {
            return lines();
        }
    }

    /** IP do servidor e jogadores online. */
    public static final class Server extends SimpleHud {
        private final ModuleContext ctx;

        Server(ModuleContext ctx) {
            super("server", "server", ctx, Anchor.TOP_RIGHT, -4, 30, false);
            this.ctx = ctx;
        }

        @Override
        protected boolean visible() {
            return game.serverAddress() != null;
        }

        @Override
        protected List<String> lines() {
            if (game.serverAddress() == null) {
                return new ArrayList<>();
            }
            List<String> l = new ArrayList<>();
            l.add(QolModules.Streamer.on() ? ctx.t("streamer.hidden") : game.serverAddress());
            l.add(ctx.t("module.server.players", "n", game.onlinePlayers()));
            return l;
        }

        @Override
        protected List<String> preview() {
            List<String> l = new ArrayList<>();
            l.add("play.exemplo.com.br");
            l.add(ctx.t("module.server.players", "n", 128));
            return l;
        }
    }

    /** Uso de RAM do jogo. */
    public static final class Memory extends SimpleHud {
        Memory(ModuleContext ctx) {
            super("memory", "memory", ctx, Anchor.TOP_RIGHT, -4, 56, false);
        }

        @Override
        protected boolean visible() {
            return true;
        }

        static String text() {
            Runtime rt = Runtime.getRuntime();
            long used = (rt.totalMemory() - rt.freeMemory()) / 1_048_576;
            long max = rt.maxMemory() / 1_048_576;
            return "RAM " + used + "/" + max + " MB (" + (max == 0 ? 0 : used * 100 / max) + "%)";
        }

        @Override
        protected List<String> lines() {
            return one(text());
        }

        @Override
        protected List<String> preview() {
            return one(text());
        }
    }

    /** Flechas, poções, pérolas, maçãs douradas e blocos no inventário. */
    public static final class ItemCounter extends SimpleHud {
        private final ModuleContext ctx;

        ItemCounter(ModuleContext ctx) {
            super("itemcounter", "package", ctx, Anchor.MIDDLE_LEFT, 4, 60, false);
            this.ctx = ctx;
        }

        @Override
        protected List<String> lines() {
            List<String> l = new ArrayList<>();
            for (Map.Entry<String, Integer> e : game.itemCounts().entrySet()) {
                if (e.getValue() > 0) {
                    l.add(ctx.t("module.itemcounter." + e.getKey()) + ": " + e.getValue());
                }
            }
            return l;
        }

        @Override
        protected List<String> preview() {
            List<String> l = new ArrayList<>();
            l.add(ctx.t("module.itemcounter.arrows") + ": 64");
            l.add(ctx.t("module.itemcounter.pearls") + ": 3");
            return l;
        }
    }

    /** Sequência de golpes seus sem tomar dano. */
    public static final class Combo extends SimpleHud {
        private int combo;
        private long lastHit;
        private final ModuleContext ctx;

        Combo(ModuleContext ctx) {
            super("combo", "combo", ctx, Anchor.CENTER, 0, 30, false);
            this.ctx = ctx;
        }

        public int combo() {
            return combo;
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.AttackEntity.class,
                    e -> {
                        combo++;
                        lastHit = ctx.clock.getAsLong();
                    });
            on(
                    Events.ClientTick.class,
                    e -> {
                        if (!e.pre || game == null) {
                            return;
                        }
                        if (game.hurtTime() > 0 || ctx.clock.getAsLong() - lastHit > 3000) {
                            combo = 0;
                        }
                    });
        }

        @Override
        protected boolean visible() {
            return combo > 1;
        }

        @Override
        protected List<String> lines() {
            return combo > 1
                    ? one(ctx.t("module.combo.text", "n", combo))
                    : new ArrayList<String>();
        }

        @Override
        protected List<String> preview() {
            return one(ctx.t("module.combo.text", "n", 5));
        }
    }

    /** Distância do seu último golpe (só informação). Sensível para servidores. */
    public static final class Reach extends SimpleHud {
        private double last = -1;
        private long when;
        private final ModuleContext ctx;

        Reach(ModuleContext ctx) {
            super("reach", "ruler", ctx, Anchor.CENTER, 0, 42, true);
            this.ctx = ctx;
        }

        public double last() {
            return last;
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.AttackEntity.class,
                    e -> {
                        last = e.distance;
                        when = ctx.clock.getAsLong();
                    });
        }

        @Override
        protected boolean visible() {
            return last >= 0 && ctx.clock.getAsLong() - when < 3000;
        }

        @Override
        protected List<String> lines() {
            return visible()
                    ? one(String.format(Locale.ROOT, "%.2f m", last))
                    : new ArrayList<String>();
        }

        @Override
        protected List<String> preview() {
            return one("2.87 m");
        }
    }

    /** Blocos por segundo (horizontal). */
    public static final class Speed extends SimpleHud {
        private double lastX;
        private double lastZ;
        private double speed;
        private boolean has;

        Speed(ModuleContext ctx) {
            super("speed", "run", ctx, Anchor.BOTTOM_CENTER, 0, -60, false);
        }

        public double speed() {
            return speed;
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.ClientTick.class,
                    e -> {
                        if (!e.pre || game == null || !game.inWorld()) {
                            has = false;
                            return;
                        }
                        double x = game.x();
                        double z = game.z();
                        if (has) {
                            double perTick = Math.hypot(x - lastX, z - lastZ);
                            speed = speed * 0.7 + perTick * 20 * 0.3;
                        }
                        lastX = x;
                        lastZ = z;
                        has = true;
                    });
        }

        @Override
        protected List<String> lines() {
            return one(String.format(Locale.ROOT, "%.2f m/s", speed));
        }

        @Override
        protected List<String> preview() {
            return one("5.61 m/s");
        }
    }

    /** Resource pack em uso. */
    public static final class PackDisplay extends SimpleHud {
        PackDisplay(ModuleContext ctx) {
            super("packdisplay", "grass", ctx, Anchor.BOTTOM_LEFT, 4, -20, false);
        }

        @Override
        protected boolean visible() {
            return game.resourcePack() != null;
        }

        @Override
        protected List<String> lines() {
            String p = game.resourcePack();
            return p == null ? new ArrayList<String>() : one(p.replaceAll("\\.zip$", ""));
        }

        @Override
        protected List<String> preview() {
            return one("Pack PvP 16x");
        }
    }

    /** Saturação da fome. */
    public static final class Saturation extends SimpleHud {
        private final ModuleContext ctx;

        Saturation(ModuleContext ctx) {
            super("saturation", "food", ctx, Anchor.BOTTOM_CENTER, 50, -40, false);
            this.ctx = ctx;
        }

        @Override
        protected List<String> lines() {
            return one(
                    ctx.t(
                            "module.saturation.text",
                            "n",
                            String.format(Locale.ROOT, "%.1f", game.saturation())));
        }

        @Override
        protected List<String> preview() {
            return one(ctx.t("module.saturation.text", "n", "5.0"));
        }
    }

    /** Cronômetro manual: a tecla (padrão J) inicia, pausa e zera. */
    public static final class Stopwatch extends SimpleHud {
        private final KeybindSetting key = setting(new KeybindSetting("key", 36));
        private long startedAt = -1;
        private long elapsed;
        private int presses;
        private final ModuleContext ctx;

        Stopwatch(ModuleContext ctx) {
            super("stopwatch", "clock", ctx, Anchor.TOP_CENTER, 0, 20, false);
            this.ctx = ctx;
        }

        /** 1º toque inicia, 2º pausa, 3º zera. */
        public void press() {
            long now = ctx.clock.getAsLong();
            switch (presses % 3) {
                case 0:
                    startedAt = now;
                    elapsed = 0;
                    break;
                case 1:
                    elapsed += now - startedAt;
                    startedAt = -1;
                    break;
                default:
                    elapsed = 0;
                    startedAt = -1;
            }
            presses++;
        }

        public long millis() {
            return elapsed + (startedAt >= 0 ? ctx.clock.getAsLong() - startedAt : 0);
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.KeyInput.class,
                    e -> {
                        if (e.pressed && !e.inGui && key.isBound() && e.key == key.get()) {
                            press();
                        }
                    });
        }

        @Override
        protected List<String> lines() {
            long ms = millis();
            return one(
                    String.format(
                            Locale.ROOT,
                            "⏱ %d:%02d.%d",
                            ms / 60000,
                            ms / 1000 % 60,
                            ms / 100 % 10));
        }

        @Override
        protected List<String> preview() {
            return one("⏱ 1:23.4");
        }
    }

    /** Toggle Sneak: aperte agachar uma vez para ficar agachado. */
    public static final class ToggleSneak extends Module {
        private boolean toggled;
        private boolean wasDown;

        ToggleSneak(ModuleContext ctx) {
            super("togglesneak", Category.MOVEMENT, "sneak", false, true);
        }

        public boolean toggled() {
            return toggled;
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.ClientTick.class,
                    e -> {
                        if (!e.pre || !game.inWorld()) {
                            return;
                        }
                        boolean down = game.isSneakKeyPhysicallyDown();
                        if (down && !wasDown && !game.inGui()) {
                            toggled = !toggled;
                        }
                        wasDown = down;
                        game.setSneakKey(toggled || down);
                    });
        }

        @Override
        protected void onDisable() {
            toggled = false;
            if (game != null) {
                game.setSneakKey(false);
            }
        }
    }

    /** Brilho máximo (gamma). Sensível para servidores. Restaura o brilho ao desligar. */
    public static final class Fullbright extends Module {
        private float previous = -1;

        Fullbright(ModuleContext ctx) {
            super("fullbright", Category.VISUAL, "sun", false, true);
        }

        @Override
        protected void onEnable() {
            previous = game.gamma();
            game.setGamma(10f);
        }

        @Override
        protected void onDisable() {
            if (previous >= 0 && game != null) {
                game.setGamma(previous);
            }
        }
    }
}
