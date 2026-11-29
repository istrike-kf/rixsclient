package dev.rixsclient.common.modules;

import dev.rixsclient.common.core.MinigamePacks;
import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.TextSetting;
import java.util.ArrayList;
import java.util.List;

/** Minigames (BedWars, SkyWars e afins): contadores da partida e Auto GG, pelos padrões de chat. */
public final class MinigameModules {
    private MinigameModules() {}

    public static List<Module> create(ModuleContext ctx, MinigamePacks packs) {
        List<Module> out = new ArrayList<>();
        out.add(new Tracker(ctx, packs));
        out.add(new AutoGg(ctx, packs));
        return out;
    }

    static MinigamePacks.Kind classify(
            MinigamePacks packs, dev.rixsclient.common.game.Game game, String text) {
        MinigamePacks.Pack pack = packs.forServer(game.serverAddress());
        return pack == null ? MinigamePacks.Kind.NONE : pack.classify(text, game.playerName());
    }

    /** Kills, kills finais e camas da partida atual. Zera quando a partida acaba ou você sai. */
    public static final class Tracker extends SimpleHud {
        private final ModuleContext ctx;
        private final MinigamePacks packs;
        private final BooleanSetting showDeaths = setting(new BooleanSetting("deaths", true));
        private int kills;
        private int finals;
        private int beds;
        private int deaths;

        Tracker(ModuleContext ctx, MinigamePacks packs) {
            super("minigame", "swords", ctx, Anchor.MIDDLE_RIGHT, -4, 0, false);
            this.ctx = ctx;
            this.packs = packs;
        }

        public int kills() {
            return kills;
        }

        public int finals() {
            return finals;
        }

        public int beds() {
            return beds;
        }

        public int deaths() {
            return deaths;
        }

        private void reset() {
            kills = 0;
            finals = 0;
            beds = 0;
            deaths = 0;
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.ChatReceive.class,
                    e -> {
                        switch (classify(packs, game, e.text)) {
                            case FINAL_KILL:
                                finals++;
                                kills++;
                                break;
                            case KILL:
                                kills++;
                                break;
                            case BED:
                                beds++;
                                break;
                            case DEATH:
                                deaths++;
                                break;
                            default:
                                break;
                        }
                    });
            on(Events.WorldJoin.class, e -> reset());
        }

        @Override
        protected boolean visible() {
            return game.inWorld() && game.serverAddress() != null;
        }

        @Override
        protected List<String> lines() {
            List<String> l = new ArrayList<>();
            l.add(ctx.t("module.minigame.kills", "n", kills));
            if (finals > 0) {
                l.add(ctx.t("module.minigame.finals", "n", finals));
            }
            if (beds > 0) {
                l.add(ctx.t("module.minigame.beds", "n", beds));
            }
            if (showDeaths.on()) {
                l.add(ctx.t("module.minigame.death", "n", deaths));
            }
            return l;
        }

        @Override
        protected List<String> preview() {
            List<String> l = new ArrayList<>();
            l.add(ctx.t("module.minigame.kills", "n", 7));
            l.add(ctx.t("module.minigame.finals", "n", 2));
            l.add(ctx.t("module.minigame.beds", "n", 1));
            return l;
        }
    }

    /**
     * Manda uma mensagem (gg) quando a partida acaba. Uma vez por partida, com limite anti-spam.
     */
    public static final class AutoGg extends Module {
        private final TextSetting text = setting(new TextSetting("text", "gg", 32));
        private final ModuleContext ctx;
        private final MinigamePacks packs;
        private long last = Long.MIN_VALUE / 2;

        /** Intervalo mínimo entre duas mensagens automáticas. */
        public static final long COOLDOWN_MS = 15_000;

        AutoGg(ModuleContext ctx, MinigamePacks packs) {
            super("autogg", Category.UTILITY, "message", false, true);
            this.ctx = ctx;
            this.packs = packs;
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.ChatReceive.class,
                    e -> {
                        if (game.serverAddress() == null
                                || classify(packs, game, e.text) != MinigamePacks.Kind.GAME_END) {
                            return;
                        }
                        long now = ctx.clock.getAsLong();
                        String msg = text.get().trim();
                        if (now - last < COOLDOWN_MS || msg.isEmpty()) {
                            return;
                        }
                        last = now;
                        game.sendChatMessage(msg);
                    });
        }
    }
}
