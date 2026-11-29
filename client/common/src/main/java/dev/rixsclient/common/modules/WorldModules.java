package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.ColorSetting;
import dev.rixsclient.common.setting.KeybindSetting;
import dev.rixsclient.common.setting.ModeSetting;
import dev.rixsclient.common.setting.NumberSetting;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Módulos visuais e de qualidade de vida do catálogo (seção 3.6). A parte que desenha fica no
 * adaptador da versão; aqui ficam as opções e a lógica que dá para testar sem o jogo.
 */
public final class WorldModules {
    private WorldModules() {}

    public static List<Module> create(ModuleContext ctx) {
        List<Module> out = new ArrayList<>();
        out.add(new Chat(ctx));
        out.add(new Scoreboard());
        out.add(new BlockOutline());
        out.add(new TimeChanger());
        out.add(new LowFire());
        out.add(new Perspective());
        out.add(new ChunkBorders());
        out.add(new OwnNametag());
        return out;
    }

    /** Chat: horário nas mensagens e mensagens repetidas agrupadas (x2, x3...). */
    public static final class Chat extends Module {
        private final BooleanSetting timestamps = setting(new BooleanSetting("timestamps", true));
        private final ModeSetting format = setting(new ModeSetting("format", "24h", "24h", "12h"));
        private final BooleanSetting stack = setting(new BooleanSetting("stack", true));
        private final ModuleContext ctx;
        private String last;
        private int count;
        private int lastId;
        private int nextId = FIRST_ID;
        private static final int FIRST_ID = 0x52580000;

        Chat(ModuleContext ctx) {
            super("chat", Category.UTILITY, "message", true, false);
            this.ctx = ctx;
            format.visibleWhen(timestamps::on);
        }

        /**
         * Como mostrar uma linha: id (o mesmo id substitui a linha anterior), prefixo e contagem.
         */
        public static final class Line {
            public final int id;
            public final String prefix;
            public final int count;

            Line(int id, String prefix, int count) {
                this.id = id;
                this.prefix = prefix;
                this.count = count;
            }

            /** Sufixo " (x3)" quando repetiu. */
            public String suffix() {
                return count > 1 ? " (x" + count + ")" : "";
            }
        }

        public Line onMessage(String plain) {
            String key = plain == null ? "" : plain.trim();
            String prefix =
                    timestamps.on()
                            ? "["
                                    + new SimpleDateFormat(
                                                    format.is("12h") ? "hh:mm a" : "HH:mm",
                                                    Locale.ROOT)
                                            .format(new Date(ctx.clock.getAsLong()))
                                    + "] "
                            : "";
            if (stack.on() && !key.isEmpty() && key.equals(last)) {
                count++;
                return new Line(lastId, prefix, count);
            }
            last = key;
            count = 1;
            lastId = nextId;
            nextId = nextId == FIRST_ID + 0xFFFF ? FIRST_ID : nextId + 1;
            return new Line(lastId, prefix, 1);
        }
    }

    /** Scoreboard: normal, sem os números vermelhos, ou escondido. */
    public static final class Scoreboard extends Module {
        private final ModeSetting mode =
                setting(new ModeSetting("mode", "hideNumbers", "normal", "hideNumbers", "hidden"));

        private final dev.rixsclient.common.setting.NumberSetting scale =
                setting(
                        new dev.rixsclient.common.setting.NumberSetting(
                                "scale", 1, 0.5, 2, 0.05, "x"));
        private final dev.rixsclient.common.setting.NumberSetting offsetX =
                setting(
                        new dev.rixsclient.common.setting.NumberSetting(
                                "offsetX", 0, -400, 50, 1, ""));
        private final dev.rixsclient.common.setting.NumberSetting offsetY =
                setting(
                        new dev.rixsclient.common.setting.NumberSetting(
                                "offsetY", 0, -200, 200, 1, ""));

        Scoreboard() {
            super("scoreboard", Category.HUD, "list", false, false);
        }

        /** {escala, deslocamento X, deslocamento Y}, ou nulo para o padrão. */
        public float[] transform() {
            return isEnabled()
                    ? new float[] {scale.asFloat(), offsetX.asFloat(), offsetY.asFloat()}
                    : null;
        }

        public boolean hidden() {
            return isEnabled() && mode.is("hidden");
        }

        public boolean hideNumbers() {
            return isEnabled() && mode.is("hideNumbers");
        }
    }

    /** Contorno do bloco mirado: cor e espessura. */
    public static final class BlockOutline extends Module {
        private final ColorSetting color = setting(new ColorSetting("color", 0xCCFF2D55));
        private final BooleanSetting fill = setting(new BooleanSetting("fill", false));
        private final ColorSetting fillColor = setting(new ColorSetting("fillColor", 0x26FF2D55));
        private final NumberSetting width = setting(new NumberSetting("width", 3, 1, 8, 1, " px"));

        BlockOutline() {
            super("blockoutline", Category.VISUAL, "box", false, false);
        }

        public int argb(long now) {
            return color.argb(now, 0);
        }

        public float width() {
            return width.asFloat();
        }

        /** Cor do preenchimento, ou 0 se desligado. */
        public int fill(long now) {
            return fill.on() ? fillColor.argb(now, 0) : 0;
        }
    }

    /** Hora do dia e clima só na sua tela. */
    public static final class TimeChanger extends Module {
        private final NumberSetting time =
                setting(new NumberSetting("time", 6000, 0, 23999, 500, ""));
        private final BooleanSetting clearWeather = setting(new BooleanSetting("clear", true));

        TimeChanger() {
            super("timechanger", Category.VISUAL, "sun", false, false);
        }

        /** Hora fixa (0 a 23999), ou -1 para usar a do servidor. */
        public long time() {
            return isEnabled() ? time.asInt() : -1;
        }

        public boolean clearWeather() {
            return isEnabled() && clearWeather.on();
        }
    }

    /** Fogo mais baixo na tela quando você está pegando fogo. */
    public static final class LowFire extends Module {
        private final NumberSetting height =
                setting(new NumberSetting("height", 0.3, 0, 0.6, 0.05, ""));

        LowFire() {
            super("lowfire", Category.VISUAL, "flame", false, false);
        }

        /** Quanto descer o fogo (0 = normal). */
        public float offset() {
            return isEnabled() ? height.asFloat() : 0f;
        }
    }

    /** Segurar uma tecla para ver de trás ou de frente; solta e volta. */
    public static final class Perspective extends Module {
        private final KeybindSetting key = setting(new KeybindSetting("key", 33)); // F
        private final ModeSetting view = setting(new ModeSetting("view", "back", "back", "front"));
        private int saved = -1;

        Perspective() {
            super("perspective", Category.CAMERA, "eye", false, false);
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.KeyInput.class,
                    e -> {
                        if (e.key != key.get() || !key.isBound()) {
                            return;
                        }
                        if (e.pressed && !e.inGui && saved < 0) {
                            saved = game.perspective();
                            game.setPerspective(view.is("front") ? 2 : 1);
                        } else if (!e.pressed && saved >= 0) {
                            game.setPerspective(saved);
                            saved = -1;
                        }
                    });
        }

        @Override
        protected void onDisable() {
            if (saved >= 0 && game != null) {
                game.setPerspective(saved);
                saved = -1;
            }
        }
    }

    /** Bordas do chunk em que você está. */
    public static final class ChunkBorders extends Module {
        private final ColorSetting color = setting(new ColorSetting("color", 0xFFFFD60A));

        ChunkBorders() {
            super("chunkborders", Category.UTILITY, "grid", false, false);
        }

        public int argb(long now) {
            return color.argb(now, 0);
        }
    }

    /** Mostra a sua própria nametag na terceira pessoa (F5). */
    public static final class OwnNametag extends Module {
        OwnNametag() {
            super("ownnametag", Category.VISUAL, "tag", false, false);
        }
    }
}
