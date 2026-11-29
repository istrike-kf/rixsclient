package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;

/**
 * Identidade visual da RixsUI: animações (easing), o fundo cinematográfico (brasas, feixe de luz e
 * vinheta) e o estilo dos botões, usado tanto nas telas do Rixs quanto nas do Minecraft.
 */
public final class Fx {
    private Fx() {}

    /** Relógio da interface em ms. */
    public static long now() {
        return System.currentTimeMillis();
    }

    public static float clamp01(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    public static float easeOutCubic(float t) {
        t = clamp01(t);
        float u = 1 - t;
        return 1 - u * u * u;
    }

    public static float easeInOutCubic(float t) {
        t = clamp01(t);
        return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    }

    /** Leve "passada" no fim (bom para entradas). */
    public static float easeOutBack(float t) {
        t = clamp01(t);
        float c1 = 1.4f;
        float c3 = c1 + 1;
        float u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    }

    /** Progresso de 0 a 1 de uma animação que começou em {@code start} e dura {@code ms}. */
    public static float progress(long start, long delay, long ms) {
        return clamp01((now() - start - delay) / (float) ms);
    }

    /** Aproxima {@code value} de {@code target} suavemente (independe do FPS). */
    public static float approach(float value, float target, float dtMs, float speed) {
        float k = 1 - (float) Math.exp(-dtMs / 1000f * speed);
        return value + (target - value) * k;
    }

    public static int mix(int a, int b, float t) {
        t = clamp01(t);
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * t) << 24)
                | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8)
                | Math.round(ab + (bb - ab) * t);
    }

    /** Multiplica a opacidade da cor. */
    public static int fade(int argb, float alpha) {
        int a = Math.round(((argb >>> 24) & 0xFF) * clamp01(alpha));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    // ---------------------------------------------------------------- fundo

    private static final int BG_TOP = 0xFF0B0A10;
    private static final int BG_BOTTOM = 0xFF140609;
    private static final int EMBERS = 70;

    /** Brasas, feixe e luzes animadas (dá para desligar no módulo Visual Rixs). */
    public static boolean animated = true;

    /** Pseudo-aleatório estável (o mesmo valor para o mesmo índice). */
    private static float hash(int i, int salt) {
        int h = i * 374761393 + salt * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0xFFFFFF;
    }

    /**
     * Fundo cinematográfico: degradê escuro, luz vermelha respirando, feixe de luz que passa,
     * brasas subindo e vinheta. {@code intensity} de 0 a 1 (0 = só o degradê).
     */
    public static void background(Renderer2D r, float w, float h, float intensity) {
        long t = now();
        r.fillGradient(0, 0, w, h, BG_TOP, BG_BOTTOM);
        if (!animated) {
            r.drawGlow(w * 0.5f, h * 1.05f, h * 0.9f, fade(0x55FF2D55, intensity));
            vignette(r, w, h, 0.85f);
            return;
        }
        float breathe = 0.75f + 0.25f * (float) Math.sin(t / 2400.0);
        // Luzes grandes e suaves.
        r.drawGlow(w * 0.5f, h * 1.1f, h * 1.1f, fade(0x88FF2D55, breathe * intensity));
        r.drawGlow(w * 0.12f, h * 0.15f, h * 0.55f, fade(0x22FF6A3D, intensity));
        r.drawGlow(w * 0.9f, h * 0.3f, h * 0.5f, fade(0x1A8A2BE2, intensity));
        // Feixe de luz atravessando a tela a cada ~9 s.
        float sweep = ((t % 9000L) / 9000f) * 1.6f - 0.3f;
        r.drawGlow(w * sweep, h * 0.45f, h * 0.5f, fade(0x22FFD0D8, intensity));
        embers(r, w, h, intensity);
        vignette(r, w, h, 0.85f);
    }

    /** Brasas subindo (partículas de luz). */
    public static void embers(Renderer2D r, float w, float h, float intensity) {
        if (!animated) {
            return;
        }
        long t = now();
        for (int i = 0; i < EMBERS; i++) {
            float speed = 0.012f + hash(i, 1) * 0.03f;
            float travel = h + 40;
            float y = h + 20 - ((t * speed + hash(i, 2) * travel) % travel);
            float x = hash(i, 3) * w + (float) Math.sin(t / 1300.0 + i) * (6 + hash(i, 4) * 10);
            float life = 1 - (h - y) / travel;
            float size = 0.8f + hash(i, 5) * 1.6f;
            int color = hash(i, 6) > 0.7f ? 0xFFFFB347 : 0xFFFF2D55;
            float a = life * (0.35f + 0.65f * hash(i, 7)) * intensity;
            r.drawGlow(x, y, size * 5, fade(color, a * 0.5f));
            r.fillRect(x - size / 2, y - size / 2, size, size, fade(color, a));
        }
    }

    /** Escurece as bordas. */
    public static void vignette(Renderer2D r, float w, float h, float strength) {
        int dark = fade(0xFF000000, strength);
        r.fillGradient(0, 0, w, h * 0.22f, dark, 0);
        r.fillGradient(0, h * 0.78f, w, h * 0.22f, 0, dark);
        r.fillGradientH(0, 0, w * 0.18f, h, fade(dark, 0.7f), 0);
        r.fillGradientH(w * 0.82f, 0, w * 0.18f, h, 0, fade(dark, 0.7f));
    }

    /** Barras de cinema (0 = fora da tela, 1 = fechadas na altura indicada). */
    public static void letterbox(Renderer2D r, float w, float h, float amount, float barHeight) {
        float bh = barHeight * clamp01(amount);
        if (bh <= 0.5f) {
            return;
        }
        r.fillRect(0, 0, w, bh, 0xFF000000);
        r.fillRect(0, h - bh, w, bh, 0xFF000000);
    }

    /** Fundo para menus com o mundo aberto atrás (pausa, inventário...). */
    public static void overlay(Renderer2D r, float w, float h) {
        r.fillGradient(0, 0, w, h, 0x99070709, 0xCC12060A);
        vignette(r, w, h, 0.5f);
    }

    // ---------------------------------------------------------------- botões

    /**
     * Botão no estilo do Rixs. {@code hover} de 0 a 1 (animado por quem chama).
     *
     * @param primary botão de destaque (vermelho)
     */
    public static void button(
            Renderer2D r,
            float x,
            float y,
            float w,
            float h,
            String label,
            boolean primary,
            boolean enabled,
            float hover) {
        float hv = enabled ? clamp01(hover) : 0;
        if (primary && enabled) {
            r.drawGlow(x + w / 2, y + h / 2, w * 0.55f, fade(0x55FF2D55, 0.4f + 0.6f * hv));
        } else if (hv > 0.01f) {
            r.drawGlow(x + w / 2, y + h / 2, w * 0.5f, fade(0x30FF2D55, hv));
        }
        int base =
                !enabled
                        ? 0xB0141418
                        : primary
                                ? mix(Theme.ACCENT_STRONG, Theme.ACCENT, hv)
                                : mix(0xC81A1A20, 0xE6282830, hv);
        r.fillRoundedRect(x, y, w, h, 3, base);
        // Brilho no topo (vidro).
        r.fillGradient(x + 1, y + 1, w - 2, h / 2f, fade(0xFFFFFFFF, primary ? 0.18f : 0.06f), 0);
        // Borda e barra de destaque que cresce do centro.
        if (!primary) {
            r.outlineRect(x, y, w, h, fade(0xFFFFFFFF, 0.05f + 0.06f * hv));
            float bar = (w - 8) * hv;
            if (bar > 0.5f) {
                r.fillRect(x + w / 2 - bar / 2, y + h - 2, bar, 1.5f, Theme.ACCENT);
            }
        }
        if (label != null) {
            buttonLabel(r, x, y, w, h, label, primary, enabled, hover);
        }
    }

    /** Só o texto do botão (para quem precisa desenhar algo entre o fundo e o texto). */
    public static void buttonLabel(
            Renderer2D r,
            float x,
            float y,
            float w,
            float h,
            String label,
            boolean primary,
            boolean enabled,
            float hover) {
        float hv = enabled ? clamp01(hover) : 0;
        int text = enabled ? 0xFFFFFFFF : 0xFF6B6B75;
        float ty = y + (h - r.fontHeight()) / 2 + 1 - hv * 0.5f;
        r.drawCenteredText(label, x + w / 2, ty, text, primary || hv > 0.5f);
    }
}
