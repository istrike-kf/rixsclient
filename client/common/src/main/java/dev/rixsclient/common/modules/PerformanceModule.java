package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.NumberSetting;

/**
 * Desempenho: FPS reduzido com a janela fora de foco (economiza CPU/GPU e bateria) e limite de
 * partículas por segundo (ajuda muito em PC fraco em PvP com muitos golpes críticos).
 */
public final class PerformanceModule extends Module {
    private final BooleanSetting unfocused = setting(new BooleanSetting("unfocusedFps", true));
    private final NumberSetting unfocusedLimit =
            setting(new NumberSetting("unfocusedLimit", 15, 5, 60, 5, " FPS"));
    private final NumberSetting particles =
            setting(new NumberSetting("particlesPerSecond", 400, 50, 2000, 50, ""));
    private int savedMaxFps = -1;
    private int particlesThisSecond;
    private long second;
    private final ModuleContext ctx;

    public PerformanceModule(ModuleContext ctx) {
        super("performance", Category.PERFORMANCE, "gauge", true, false);
        this.ctx = ctx;
        unfocusedLimit.visibleWhen(unfocused::on);
    }

    /** Deixa criar a partícula? (contagem por segundo). */
    public boolean allowParticle(long now) {
        if (now / 1000 != second) {
            second = now / 1000;
            particlesThisSecond = 0;
        }
        return ++particlesThisSecond <= particles.asInt();
    }

    @Override
    protected void onSubscribe() {
        on(
                Events.ClientTick.class,
                e -> {
                    if (!e.pre || !unfocused.on()) {
                        return;
                    }
                    boolean focused = game.windowFocused();
                    if (!focused && savedMaxFps < 0) {
                        savedMaxFps = game.maxFps();
                        game.setMaxFps(Math.min(savedMaxFps, unfocusedLimit.asInt()));
                    } else if (focused && savedMaxFps >= 0) {
                        game.setMaxFps(savedMaxFps);
                        savedMaxFps = -1;
                    }
                });
        on(
                Events.SpawnParticle.class,
                e -> {
                    if (!allowParticle(ctx.clock.getAsLong())) {
                        e.cancel();
                    }
                });
    }

    @Override
    protected void onDisable() {
        if (savedMaxFps >= 0 && game != null) {
            game.setMaxFps(savedMaxFps);
            savedMaxFps = -1;
        }
    }
}
