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
        r.drawText(label, x, y + (h - r.fontHeight()) / 2 + 1, Theme.TEXT, false);
        boolean on = value.getAsBoolean();
        float sw = 22;
        float sh = 12;
        float sx = x + w - sw;
        float sy = y + (h - sh) / 2;
        long now = Fx.now();
        knob = knob < 0 ? (on ? 1 : 0) : Fx.approach(knob, on ? 1 : 0, now - last, 18);
        last = now;
        if (knob > 0.05f) {
            r.drawGlow(sx + sw / 2, sy + sh / 2, sw, Fx.fade(0x40FF2D55, knob));
        }
        r.fillRoundedRect(sx, sy, sw, sh, 6, Fx.mix(Theme.SURFACE3, Theme.ACCENT_STRONG, knob));
        float kx = sx + 2 + (sw - sh) * knob;
        r.fillRoundedRect(kx, sy + 2, sh - 4, sh - 4, 4, 0xFFFFFFFF);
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
