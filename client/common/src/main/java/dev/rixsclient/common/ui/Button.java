package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.function.Supplier;

/** Botão da RixsUI: brilho e barra animados no hover e entrada animada opcional. */
public final class Button extends Widget {
    private final Supplier<String> label;
    private final Runnable action;
    private final boolean primary;
    private float hover;
    private long last = Fx.now();
    private long enterStart = -1;
    private long enterDelay;

    public Button(Supplier<String> label, boolean primary, Runnable action) {
        this.label = label;
        this.primary = primary;
        this.action = action;
    }

    /** Entra deslizando de baixo, começando {@code delay} ms depois de {@code start}. */
    public Button enter(long start, long delay) {
        this.enterStart = start;
        this.enterDelay = delay;
        return this;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        hover = Fx.approach(hover, hovered(mx, my) ? 1 : 0, now - last, 14);
        last = now;
        float p = enterStart < 0 ? 1 : Fx.easeOutBack(Fx.progress(enterStart, enterDelay, 520));
        if (p <= 0.001f) {
            return;
        }
        r.push();
        r.translate(0, (1 - p) * 14);
        Fx.button(r, x, y, w, h, label.get(), primary, true, hover);
        r.pop();
    }

    @Override
    public boolean mouseClicked(float mx, float my, int button) {
        if (button == 0 && hovered(mx, my)) {
            action.run();
            return true;
        }
        return false;
    }
}
