package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.Locale;
import java.util.function.Supplier;

/** Botão largo de vidro com texto em letras espaçadas (menu principal). */
public final class GlassButton extends Widget {
    private final Supplier<String> label;
    private final Runnable action;
    private float hover;
    private long last = Fx.now();
    private long enterStart = -1;
    private long enterDelay;

    public GlassButton(Supplier<String> label, Runnable action) {
        this.label = label;
        this.action = action;
    }

    public GlassButton enter(long start, long delay) {
        this.enterStart = start;
        this.enterDelay = delay;
        return this;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        hover = Fx.approach(hover, hovered(mx, my) ? 1 : 0, now - last, 12);
        last = now;
        float p = enterStart < 0 ? 1 : Fx.easeOutCubic(Fx.progress(enterStart, enterDelay, 600));
        if (p <= 0.001f) {
            return;
        }
        r.push();
        r.translate(0, (1 - p) * 12);
        if (hover > 0.01f) {
            r.drawGlow(x + w / 2, y + h / 2, w * 0.45f, Fx.fade(0x33FF2D55, hover * p));
        }
        r.fillRoundedRect(x, y, w, h, 3, Fx.fade(Fx.mix(0x66101014, 0x8C1C1620, hover), p));
        r.fillGradient(x + 1, y + 1, w - 2, h / 2f, Fx.fade(0x14FFFFFF, p), 0);
        r.outlineRect(x, y, w, h, Fx.fade(Fx.mix(0x40FFFFFF, Theme.ACCENT, hover), p));
        // Linha de destaque que cresce do centro no hover.
        float bar = (w - 20) * hover;
        if (bar > 0.5f) {
            r.fillGradientH(
                    x + w / 2 - bar / 2, y + h - 1.5f, bar / 2, 1, 0, Fx.fade(Theme.ACCENT, p));
            r.fillGradientH(x + w / 2, y + h - 1.5f, bar / 2, 1, Fx.fade(Theme.ACCENT, p), 0);
        }
        String text = label.get().toUpperCase(Locale.ROOT);
        float size = Math.min(9.5f, h * 0.42f);
        float spacing = size * (0.45f + 0.1f * hover);
        float tw = Fx.spacedWidth(r, text, size, spacing);
        Fx.drawSpaced(
                r,
                text,
                x + w / 2 - tw / 2,
                y + (h - size) / 2f - 0.5f,
                Fx.fade(Fx.mix(0xFFE6E6EC, 0xFFFFFFFF, hover), p),
                size,
                spacing);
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
