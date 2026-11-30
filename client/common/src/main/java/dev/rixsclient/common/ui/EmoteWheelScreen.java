package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.modules.EmoteModule;
import dev.rixsclient.render.Renderer2D;
import java.util.Locale;

/**
 * Roda de emotes da Rixs: os gomos saem do centro girando, o gomo apontado cresce e fica vermelho,
 * um ponteiro liga o centro ao gomo e, ao escolher, a roda pisca e se fecha num corte.
 */
public final class EmoteWheelScreen extends UiScreen {
    private static final int ARC_STEPS = 10;
    private final RixsCore core;
    private final EmoteModule emotes;
    private final float[] hover = new float[EmoteModule.EMOTES.length];
    private long opened;
    private long last = Fx.now();
    private int hovered = -1;
    private float pointer = Float.NaN;
    private long closing = -1;
    private int chosen = -1;

    public EmoteWheelScreen(RixsCore core, EmoteModule emotes) {
        this.core = core;
        this.emotes = emotes;
    }

    @Override
    protected void layout() {
        opened = Fx.now();
    }

    private float radius() {
        return Math.min(width, height) * 0.34f;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        int n = EmoteModule.EMOTES.length;
        float cx = width / 2;
        float cy = height / 2;

        // Abertura e fechamento.
        float open = Fx.easeOutCubic(Fx.progress(opened, 0, 380));
        float close = closing < 0 ? 0 : Fx.easeInOutCubic(Fx.progress(closing, 120, 220));
        if (closing >= 0 && now - closing > 360) {
            host.close();
            return;
        }
        float vis = open * (1 - close);
        float outer = radius() * (0.7f + 0.3f * Fx.easeOutBack(Fx.progress(opened, 0, 420)));
        outer *= 1 + close * 0.15f;
        float inner = outer * 0.42f;

        r.fillRect(0, 0, width, height, Fx.fade(0x99050507, vis));
        Fx.vignette(r, width, height, 0.8f * vis);
        r.drawGlow(cx, cy, outer * 1.4f, Fx.fade(0x26FF2E4D, vis));

        // Qual gomo está apontado.
        double ang = Math.atan2(my - cy, mx - cx);
        double dist = Math.hypot(mx - cx, my - cy);
        if (closing < 0) {
            hovered = -1;
            if (dist > inner * 0.6f) {
                double a = (ang + Math.PI / 2 + Math.PI * 2 + Math.PI / n) % (Math.PI * 2);
                hovered = (int) (a / (Math.PI * 2 / n));
            }
        }

        double step = Math.PI * 2 / n;
        double gap = 0.035;
        // Os gomos entram girando, um depois do outro.
        for (int i = 0; i < n; i++) {
            boolean hov = i == hovered;
            hover[i] = Fx.approach(hover[i], hov ? 1 : 0, dt, 16);
            float h = Fx.easeOutCubic(hover[i]);
            float in = Fx.easeOutCubic(Fx.progress(opened, 40 + i * 28L, 340));
            float a = vis * in;
            if (a <= 0.001f) {
                continue;
            }
            double spin = (1 - in) * -0.6;
            double a0 = -Math.PI / 2 - step / 2 + i * step + gap + spin;
            double a1 = a0 + step - gap * 2;
            float ro = outer * (0.85f + 0.15f * in) + h * 6;
            float ri = inner + (1 - in) * 6;
            boolean flash = i == chosen && closing >= 0;
            int base = Fx.mix(0xE6121318, 0xF0301018, h);
            if (flash) {
                base = Fx.mix(Rx.RED, 0xFFFFFFFF, 1 - Fx.progress(closing, 0, 160));
            }
            ring(
                    r,
                    cx,
                    cy,
                    ri,
                    ro,
                    a0,
                    a1,
                    Fx.fade(base, a),
                    Fx.fade(Fx.mix(base, 0xF0181920, 0.5f), a));
            // Borda externa: fina; vermelha no apontado.
            ring(
                    r,
                    cx,
                    cy,
                    ro - (1 + h * 1.5f),
                    ro,
                    a0,
                    a1,
                    Fx.fade(Fx.mix(0xFF2A2B33, Rx.RED, h), a),
                    Fx.fade(Fx.mix(0xFF2A2B33, Rx.RED, h), a));
            // Rótulo no meio do gomo.
            double mid = (a0 + a1) / 2;
            float lr = (ri + ro) / 2;
            float lx = cx + (float) Math.cos(mid) * lr;
            float ly = cy + (float) Math.sin(mid) * lr;
            r.drawSmoothCentered(
                    String.format(Locale.ROOT, "%02d", i + 1),
                    lx,
                    ly - 8,
                    Fx.fade(Fx.mix(Rx.RED, 0xFFFFFFFF, h), a),
                    5.5f,
                    true);
            String label = t("emote." + EmoteModule.EMOTES[i]).toUpperCase(Locale.ROOT);
            float size = 6.5f + h * 0.8f;
            r.drawSmoothCentered(
                    label, lx, ly - 1, Fx.fade(Fx.mix(0xFFBFC0C8, 0xFFFFFFFF, h), a), size, true);
        }

        // Ponteiro do centro até o gomo apontado.
        if (hovered >= 0) {
            float target = (float) (-Math.PI / 2 + hovered * step);
            if (Float.isNaN(pointer)) {
                pointer = target;
            }
            float diff = (float) Math.atan2(Math.sin(target - pointer), Math.cos(target - pointer));
            pointer += diff * Math.min(1, dt / 1000f * 18);
            float px = (float) Math.cos(pointer);
            float py = (float) Math.sin(pointer);
            float r0 = inner * 0.72f;
            float r1 = inner - 2;
            float t = 3;
            r.fillPoly(
                    new float[] {
                        cx + px * r0 - py * t,
                        cy + py * r0 + px * t,
                        cx + px * r1,
                        cy + py * r1,
                        cx + px * r0 + py * t,
                        cy + py * r0 - px * t
                    },
                    Fx.fade(Rx.RED, vis));
        }

        // Centro: octógono chanfrado com o "R/" e o nome do emote.
        float hub = inner * 0.7f * (0.6f + 0.4f * Fx.easeOutBack(Fx.progress(opened, 60, 380)));
        Rx.chamfer(
                r,
                cx - hub,
                cy - hub,
                hub * 2,
                hub * 2,
                hub * 0.42f,
                Rx.ALL,
                Fx.fade(0xF20E0F14, vis));
        Rx.chamferStroke(
                r,
                cx - hub,
                cy - hub,
                hub * 2,
                hub * 2,
                hub * 0.42f,
                Rx.ALL,
                Fx.fade(Rx.LINE, vis));
        // Anel tracejado girando devagar em volta do centro.
        double spin = now / 2400.0;
        for (int k = 0; k < 12; k++) {
            double a0 = spin + k * Math.PI / 6;
            ring(
                    r,
                    cx,
                    cy,
                    hub + 3,
                    hub + 4.2f,
                    a0,
                    a0 + 0.22,
                    Fx.fade(0x55FF2E4D, vis),
                    Fx.fade(0x55FF2E4D, vis));
        }
        float ss = hub * 0.55f;
        r.drawImage(
                "brand/symbol",
                cx - ss * 233f / 256f / 2,
                cy - ss / 2 - 5,
                ss * 233f / 256f,
                ss,
                Fx.fade(hovered >= 0 ? 0x33FFFFFF : 0xFFFFFFFF, vis));
        String title = hovered >= 0 ? t("emote." + EmoteModule.EMOTES[hovered]) : t("emote.title");
        r.drawSmoothCentered(
                title.toUpperCase(Locale.ROOT),
                cx,
                hovered >= 0 ? cy - 4 : cy + ss / 2 - 2,
                Fx.fade(Rx.WHITE, vis),
                hovered >= 0 ? 8 : 6,
                true);

        // Dica embaixo.
        String hint = t("emote.hint").toUpperCase(Locale.ROOT);
        float hw = Fx.spacedWidth(r, hint, 5.5f, 1.3f);
        Fx.drawSpaced(r, hint, cx - hw / 2, cy - outer - 22, Fx.fade(Rx.MUTED, vis), 5.5f, 1.3f);
        super.render(r, mx, my);
    }

    /** Pedaço de anel (de {@code a0} a {@code a1}), feito de quadriláteros pequenos. */
    private static void ring(
            Renderer2D r,
            float cx,
            float cy,
            float ri,
            float ro,
            double a0,
            double a1,
            int innerColor,
            int outerColor) {
        for (int s = 0; s < ARC_STEPS; s++) {
            double t0 = a0 + (a1 - a0) * s / ARC_STEPS;
            double t1 = a0 + (a1 - a0) * (s + 1) / ARC_STEPS;
            float c0 = (float) Math.cos(t0);
            float s0 = (float) Math.sin(t0);
            float c1 = (float) Math.cos(t1);
            float s1 = (float) Math.sin(t1);
            r.fillPoly(
                    new float[] {
                        cx + c0 * ri, cy + s0 * ri,
                        cx + c0 * ro, cy + s0 * ro,
                        cx + c1 * ro, cy + s1 * ro,
                        cx + c1 * ri, cy + s1 * ri
                    },
                    new int[] {innerColor, outerColor, outerColor, innerColor});
        }
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        if (closing >= 0) {
            return;
        }
        if (hovered >= 0) {
            chosen = hovered;
            emotes.play(EmoteModule.EMOTES[hovered]);
        }
        closing = Fx.now();
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == KEY_ESCAPE) {
            host.close();
        } else if (c >= '1' && c < '1' + EmoteModule.EMOTES.length && closing < 0) {
            chosen = c - '1';
            emotes.play(EmoteModule.EMOTES[chosen]);
            closing = Fx.now();
        }
    }
}
