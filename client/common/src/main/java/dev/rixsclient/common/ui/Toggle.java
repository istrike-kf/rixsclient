package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.function.BooleanSupplier;

/** Interruptor liga/desliga com rótulo à esquerda. */
public final class Toggle extends Widget {
    private final String label;
    private final BooleanSupplier value;
    private final Runnable flip;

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
        r.fillRoundedRect(sx, sy, sw, sh, 6, on ? Theme.ACCENT_STRONG : Theme.SURFACE3);
        r.fillRoundedRect(on ? sx + sw - sh + 2 : sx + 2, sy + 2, sh - 4, sh - 4, 4, 0xFFFFFFFF);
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
