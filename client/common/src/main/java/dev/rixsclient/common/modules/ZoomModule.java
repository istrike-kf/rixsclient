package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.KeybindSetting;
import dev.rixsclient.common.setting.NumberSetting;

/** Zoom ao segurar a tecla (padrão C), com ajuste pela rodinha. Sensível para servidores. */
public final class ZoomModule extends Module {
    /** Código LWJGL da tecla C. */
    public static final int KEY_C = 46;

    private final KeybindSetting key = setting(new KeybindSetting("key", KEY_C));
    private final NumberSetting factor = setting(new NumberSetting("factor", 4, 2, 10, 0.5, "x"));
    private final BooleanSetting scroll = setting(new BooleanSetting("scroll", true));
    private final BooleanSetting smooth = setting(new BooleanSetting("smooth", true));
    private double scrollFactor = 1;
    private double current = 1;

    public ZoomModule(ModuleContext ctx) {
        super("zoom", Category.CAMERA, "zoom", true, true);
    }

    public boolean zooming() {
        return game != null
                && game.inWorld()
                && !game.inGui()
                && key.isBound()
                && game.isKeyDown(key.get());
    }

    /** Fator atual (com a suavização), para testes e para o HUD. */
    public double currentFactor() {
        return current;
    }

    @Override
    protected void onSubscribe() {
        on(
                Events.Fov.class,
                e -> {
                    boolean z = zooming();
                    if (!z) {
                        scrollFactor = 1;
                    }
                    double target = z ? factor.get() * scrollFactor : 1;
                    current = smooth.on() ? current + (target - current) * 0.35 : target;
                    if (Math.abs(current - target) < 0.01) {
                        current = target;
                    }
                    e.fov = (float) (e.fov / current);
                    e.sensitivityFactor = (float) (1 / Math.sqrt(current));
                });
        on(
                Events.MouseScroll.class,
                e -> {
                    if (zooming() && scroll.on()) {
                        scrollFactor =
                                Math.max(
                                        0.5,
                                        Math.min(4, scrollFactor * (e.amount > 0 ? 1.25 : 0.8)));
                        e.cancel();
                    }
                });
    }
}
