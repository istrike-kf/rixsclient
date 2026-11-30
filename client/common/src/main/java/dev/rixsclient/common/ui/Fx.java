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
        r.fillGradient(0, 0, w, h, 0xFF0B0C10, 0xFF0E0F14);
        Rx.stripes(r, 0, 0, w, h, 9, 1, fade(0x05FFFFFF, intensity));
        // O corte do logo atravessando a tela, com um brilho que respira.
        float breathe = animated ? 0.75f + 0.25f * (float) Math.sin(t / 2600.0) : 1;
        float k = (h + 20) * Rx.SLANT;
        float bx = w * 0.58f + (animated ? (float) Math.sin(t / 4200.0) * 6 : 0);
        Rx.slantedH(
                r,
                bx,
                -10,
                w * 0.1f + k,
                h + 20,
                fade(0x22FF2E4D, breathe * intensity),
                fade(0x03FF2E4D, intensity));
        Rx.slanted(r, bx + w * 0.12f, -10, 1.5f + k, h + 20, fade(0x55FF2E4D, intensity));
        r.drawGlow(w * 0.5f, h * 1.1f, h * 0.9f, fade(0x44FF2E4D, breathe * intensity));
        embers(r, w, h, intensity * 0.7f);
        vignette(r, w, h, 0.8f);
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
            int color = hash(i, 6) > 0.8f ? 0xFFFFFFFF : 0xFFFF2E4D;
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
        r.fillGradient(0, 0, w, h, 0xB80B0C10, 0xD80B0C10);
        Rx.stripes(r, 0, 0, w, h, 9, 1, 0x05FFFFFF);
        r.drawGlow(w * 0.5f, h * 1.1f, h * 0.8f, 0x22FF2E4D);
        vignette(r, w, h, 0.5f);
    }

    // ---------------------------------------------------------------- botões

    static final String SPRITE_ON = "ui/sprites/switch_on";
    static final String SPRITE_OFF = "ui/sprites/switch_off";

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
        float c = Math.min(h * 0.38f, 6f);
        int corners = Rx.TL | Rx.BR;
        if (primary && enabled) {
            Rx.chamferV(
                    r,
                    x,
                    y,
                    w,
                    h,
                    c,
                    corners,
                    mix(Rx.RED, 0xFFFF5A72, hv),
                    mix(Rx.RED_DEEP, Rx.RED, hv));
            r.fillRect(x + c, y, w - c, 1, fade(0x40FFFFFF, 1));
        } else {
            Rx.chamfer(
                    r,
                    x,
                    y,
                    w,
                    h,
                    c,
                    corners,
                    enabled ? mix(0xE6131419, 0xF21D1E26, hv) : 0xB0101115);
            Rx.chamferStroke(
                    r, x, y, w, h, c, corners, enabled ? mix(Rx.LINE, 0xFF55565F, hv) : 0x80202128);
            if (hv > 0.01f) {
                // Fio vermelho inclinado que cresce no canto.
                Rx.slanted(r, x + 2, y + h - 2, (w - 4) * easeOutCubic(hv), 1.2f, Rx.RED);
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
        int text =
                enabled ? (primary ? 0xFFFFFFFF : mix(0xFFD8D9E0, 0xFFFFFFFF, hover)) : 0xFF6A6B75;
        float size = Math.min(8f, h * 0.42f);
        float ty = y + (h - size) / 2f - 0.5f;
        label = label.replaceAll("§.", "");
        String up = label.toUpperCase(java.util.Locale.ROOT);
        float sp = size * 0.18f;
        float sw = spacedWidth(r, up, size, sp);
        if (sw <= w - 10) {
            drawSpaced(r, up, x + w / 2 - sw / 2, ty, text, size, sp);
        } else if (r.smoothWidth(up, size, true) <= w - 8) {
            r.drawSmoothCentered(up, x + w / 2, ty, text, size, true);
        } else {
            r.drawSmoothCentered(label, x + w / 2, ty, text, size, true);
        }
    }

    // ---------------------------------------------------------------- texto espaçado

    public static float spacedWidth(Renderer2D r, String text, float size, float spacing) {
        float w = 0;
        for (int i = 0; i < text.length(); i++) {
            w += r.smoothWidth(String.valueOf(text.charAt(i)), size, true) + spacing;
        }
        return Math.max(0, w - spacing);
    }

    public static void drawSpaced(
            Renderer2D r, String text, float x, float y, int argb, float size, float spacing) {
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            String c = String.valueOf(text.charAt(i));
            cx += r.drawSmooth(c, cx, y, argb, size, true) + spacing;
        }
    }

    // ---------------------------------------------------------------- avisos (toasts)

    private static String toastText;
    private static long toastAt;

    /** Mostra um aviso no canto de cima (telas do Rixs). */
    public static void toast(String text) {
        toastText = text;
        toastAt = now();
    }

    /** Desenha o aviso atual (some sozinho em 3,5 s). */
    public static void renderToast(Renderer2D r, float width) {
        if (toastText == null) {
            return;
        }
        long age = now() - toastAt;
        if (age > 3800) {
            toastText = null;
            return;
        }
        float in = easeOutCubic(clamp01(age / 350f));
        float out = age > 3400 ? 1 - clamp01((age - 3400) / 400f) : 1;
        float a = in * out;
        float tw = r.smoothWidth(toastText, 7.5f, false);
        float w = tw + 34;
        float x = width - w - 10 + (1 - in) * 30;
        float y = 10;
        r.fillRoundedRect(x, y, w, 22, 4, fade(0xE60E0E12, a));
        r.outlineRect(x, y, w, 22, fade(0x30FFFFFF, a));
        r.fillRoundedRect(x + 6, y + 5, 12, 12, 6, fade(0xFF3DDC84, a));
        r.drawSmoothCentered("✓", x + 12, y + 7.5f, fade(0xFF0E0E12, a), 7, true);
        r.drawSmooth(toastText, x + 24, y + 7, fade(0xFFFFFFFF, a), 7.5f, false);
    }
}
