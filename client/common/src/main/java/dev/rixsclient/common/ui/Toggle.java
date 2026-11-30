package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.function.BooleanSupplier;

/** Interruptor liga/desliga com rótulo à esquerda. */
public final class Toggle extends Widget {
    private final String label;
    private final BooleanSupplier value;
    private final Runnable flip;
    private float knob = -1;
    private long last = Fx.now();

    public Toggle(String label, BooleanSupplier value, Runnable flip) {
        this.label = label;
        this.value = value;
        this.flip = flip;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        r.drawSmooth(label, x, y + (h - 7.5f) / 2f - 0.5f, Theme.TEXT, 7.5f, false);
        boolean on = value.getAsBoolean();
        float sw = 24;
        float sh = 10;
        float sx = x + w - sw;
        float sy = y + (h - sh) / 2;
        long now = Fx.now();
        knob = knob < 0 ? (on ? 1 : 0) : Fx.approach(knob, on ? 1 : 0, now - last, 18);
        last = now;
        Rx.toggle(r, sx, sy, sw, sh, Fx.easeOutCubic(knob), 1);
    }

    @Override
    public boolean mouseClicked(float mx, float my, int button) {
        if (button == 0 && hovered(mx, my)) {
            flip.run();
            return true;
        }
        return false;
    }
}
