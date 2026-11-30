package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Item de menu da Rixs: número pequeno, texto em caixa alta espaçado e, no hover, uma faixa
 * vermelha inclinada (o corte do logo) que entra pela esquerda enquanto o texto desliza.
 */
public final class SlashButton extends Widget {
    private final String index;
    private final Supplier<String> label;
    private final Runnable action;
    private float hover;
    private float press;
    private long last = Fx.now();
    private long enterStart = -1;
    private long enterDelay;
    private boolean primary;

    public SlashButton(String index, Supplier<String> label, Runnable action) {
        this.index = index;
        this.label = label;
        this.action = action;
    }

    public SlashButton enter(long start, long delay) {
        this.enterStart = start;
        this.enterDelay = delay;
        return this;
    }

    /** Botão principal: já nasce com um fio vermelho. */
    public SlashButton primary() {
        this.primary = true;
        return this;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        hover = Fx.approach(hover, hovered(mx, my) ? 1 : 0, dt, 14);
        press = Fx.approach(press, 0, dt, 10);
        float p = enterStart < 0 ? 1 : Fx.easeOutCubic(Fx.progress(enterStart, enterDelay, 550));
        if (p <= 0.001f) {
            return;
        }
        float ox = (1 - p) * -24;
        float hx = x + ox;
        float e = Fx.easeOutCubic(hover);
        // Base: faixa escura inclinada, bem discreta.
        Rx.slantedH(r, hx, y, w, h, Fx.fade(0x99101116, p), Fx.fade(0x00101116, p));
        // Faixa vermelha que entra no hover.
        if (e > 0.01f) {
            Rx.slantedH(
                    r,
                    hx,
                    y,
                    w * e,
                    h,
                    Fx.fade(Rx.RED_DEEP, p * e),
                    Fx.fade(Fx.mix(Rx.RED_DEEP, Rx.RED, e), p * e * 0.85f));
            Rx.slash(r, hx + w * e + 2, y + h / 2, h * 1.15f, 2, Fx.fade(Rx.WHITE, p * e));
        }
        // Fio da esquerda (vermelho no principal, cinza nos outros).
        Rx.slanted(r, hx, y, 2.5f, h, Fx.fade(primary ? Rx.RED : 0x55FFFFFF, p * (1 - e)));
        float size = Math.min(10f, h * 0.5f);
        float tx = hx + h * Rx.SLANT + 8 + e * 5 + press * 2;
        float ty = y + (h - size) / 2f - 0.5f;
        if (index != null) {
            r.drawSmooth(
                    index,
                    tx,
                    ty + size * 0.2f,
                    Fx.fade(Fx.mix(Rx.RED, 0xCCFFFFFF, e), p),
                    size * 0.62f,
                    true);
            tx += r.smoothWidth("00", size * 0.62f, true) + 7;
        }
        String text = label.get().toUpperCase(Locale.ROOT);
        Fx.drawSpaced(
                r, text, tx, ty, Fx.fade(Fx.mix(0xFFD8D9E0, 0xFFFFFFFF, e), p), size, size * 0.28f);
    }

    @Override
    public boolean mouseClicked(float mx, float my, int button) {
        if (button == 0 && hovered(mx, my)) {
            press = 1;
            action.run();
            return true;
        }
        return false;
    }
}
