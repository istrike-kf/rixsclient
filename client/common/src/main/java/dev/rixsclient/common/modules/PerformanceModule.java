package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.NumberSetting;

/**
 * Desempenho: FPS limitado fora de foco, em menus e parado (AFK), limite de partículas por segundo,
 * Entity Culling (não desenha o que está atrás de paredes) e opção de parar as texturas animadas.
 */
public final class PerformanceModule extends Module {
    private final BooleanSetting unfocused = setting(new BooleanSetting("unfocusedFps", true));
    private final NumberSetting unfocusedLimit =
            setting(new NumberSetting("unfocusedLimit", 15, 5, 60, 5, " FPS"));
    private final NumberSetting particles =
            setting(new NumberSetting("particlesPerSecond", 400, 50, 2000, 50, ""));
    private final BooleanSetting culling = setting(new BooleanSetting("entityCulling", true));
    private final BooleanSetting menuCap = setting(new BooleanSetting("menuFps", true));
    private final NumberSetting menuLimit =
            setting(new NumberSetting("menuLimit", 60, 30, 144, 5, " FPS"));
    private final BooleanSetting afk = setting(new BooleanSetting("afkFps", true));
    private final NumberSetting afkLimit =
            setting(new NumberSetting("afkLimit", 30, 5, 60, 5, " FPS"));
    private final BooleanSetting textureAnimations =
            setting(new BooleanSetting("textureAnimations", true));

    /** Minutos parado para contar como AFK. */
    public static final long AFK_MS = 5 * 60_000L;

    private int savedMaxFps = -1;
    private long lastActivity;
    private float lastYaw = Float.NaN;
    private int particlesThisSecond;
    private long second;
    private final ModuleContext ctx;

    public PerformanceModule(ModuleContext ctx) {
        super("performance", Category.PERFORMANCE, "gauge", true, false);
        this.ctx = ctx;
        unfocusedLimit.visibleWhen(unfocused::on);
        menuLimit.visibleWhen(menuCap::on);
        afkLimit.visibleWhen(afk::on);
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
        on(Events.KeyInput.class, e -> lastActivity = ctx.clock.getAsLong());
        on(Events.MouseInput.class, e -> lastActivity = ctx.clock.getAsLong());
        on(
                Events.ClientTick.class,
                e -> {
                    if (!e.pre) {
                        return;
                    }
                    long now = ctx.clock.getAsLong();
                    float yaw = game.yaw();
                    if (yaw != lastYaw || lastActivity == 0) {
                        lastYaw = yaw;
                        lastActivity = now;
                    }
                    applyLimit(limit(now));
                });
        on(
                Events.SpawnParticle.class,
                e -> {
                    if (!allowParticle(ctx.clock.getAsLong())) {
                        e.cancel();
                    }
                });
    }

    /** Limite de FPS que vale agora, ou -1 para nenhum. */
    int limit(long now) {
        int l = Integer.MAX_VALUE;
        if (unfocused.on() && !game.windowFocused()) {
            l = Math.min(l, unfocusedLimit.asInt());
        }
        if (menuCap.on() && !game.inWorld()) {
            l = Math.min(l, menuLimit.asInt());
        }
        if (afk.on() && game.inWorld() && now - lastActivity >= AFK_MS) {
            l = Math.min(l, afkLimit.asInt());
        }
        return l == Integer.MAX_VALUE ? -1 : l;
    }

    private void applyLimit(int limit) {
        if (limit > 0 && savedMaxFps < 0) {
            savedMaxFps = game.maxFps();
        }
        if (limit > 0) {
            int want = Math.min(savedMaxFps, limit);
            if (game.maxFps() != want) {
                game.setMaxFps(want);
            }
        } else if (savedMaxFps >= 0) {
            game.setMaxFps(savedMaxFps);
            savedMaxFps = -1;
        }
    }

    /** Esconder entidades que estão atrás de paredes (o adaptador faz o teste de visão)? */
    public boolean entityCulling() {
        return isEnabled() && culling.on();
    }

    /** Deixar as texturas animadas (água, lava, fogo) se mexendo? */
    public boolean textureAnimations() {
        return !isEnabled() || textureAnimations.on();
    }

    @Override
    protected void onDisable() {
        if (savedMaxFps >= 0 && game != null) {
            game.setMaxFps(savedMaxFps);
            savedMaxFps = -1;
        }
    }
}
