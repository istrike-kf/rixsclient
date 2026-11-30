package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.function.Supplier;

/** Botão quadrado com ícone; mostra o nome numa dica ao passar o mouse. */
public final class IconButton extends Widget {
    private final String icon;
    private final Supplier<String> tooltip;
    private final Runnable action;
    private float hover;
    private long last = Fx.now();
    private long enterStart = -1;
    private long enterDelay;

    public IconButton(String icon, Supplier<String> tooltip, Runnable action) {
        this.icon = icon;
        this.tooltip = tooltip;
        this.action = action;
    }

    public IconButton enter(long start, long delay) {
        this.enterStart = start;
        this.enterDelay = delay;
        return this;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        hover = Fx.approach(hover, hovered(mx, my) ? 1 : 0, now - last, 14);
        last = now;
        float p = enterStart < 0 ? 1 : Fx.easeOutCubic(Fx.progress(enterStart, enterDelay, 500));
        if (p <= 0.001f) {
            return;
        }
        r.push();
        r.translate(0, (1 - p) * 10);
        if (hover > 0.01f) {
            r.drawGlow(x + w / 2, y + h / 2, w * 0.9f, Fx.fade(0x40FF2D55, hover));
        }
        // Quadrado de vidro (estilo do menu principal).
        r.fillRoundedRect(x, y, w, h, 3, Fx.fade(Fx.mix(0x66101014, 0x8C1C1620, hover), p));
        r.fillGradient(x + 1, y + 1, w - 2, h / 2f, Fx.fade(0x14FFFFFF, p), 0);
        r.outlineRect(x, y, w, h, Fx.fade(Fx.mix(0x40FFFFFF, Theme.ACCENT, hover), p));
        float s = h * 0.52f;
        int tint = Fx.fade(Fx.mix(0xFFCFCFD6, 0xFFFFFFFF, hover), p);
        r.drawImage("ui/" + icon, x + (w - s) / 2, y + (h - s) / 2, s, s, tint);
        r.pop();
        if (hover > 0.5f) {
            String t = tooltip.get();
            float tw = r.smoothWidth(t, 7, true) + 12;
            float tx = x + w / 2 - tw / 2;
            float ty = y + h + 5;
            r.drawNineSlice("ui/sprites/chip", tx, ty, tw, 14, 20, 7, Fx.fade(0xFFFFFFFF, hover));
            r.drawSmooth(t, tx + 6, ty + 3, Fx.fade(0xFFFFFFFF, hover), 7, true);
        }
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
