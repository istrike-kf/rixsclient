package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;

/**
 * Identidade visual da Rixs: formas com cantos chanfrados a 45° (como as letras do logo), o corte
 * diagonal vermelho do "R/" e uma paleta só (preto, branco e vermelho Rixs). Toda tela nova usa
 * estas peças em vez de cartões arredondados e degradês.
 */
public final class Rx {
    private Rx() {}

    // Paleta oficial (quadro da marca).
    public static final int RED = 0xFFFF2E4D;
    public static final int RED_DEEP = 0xFFC4103A;
    public static final int BG = 0xFF0E0F14;
    public static final int INK = 0xFF14151A;
    public static final int WHITE = 0xFFF4F5F8;
    public static final int MUTED = 0xFF8A8B96;
    public static final int DIM = 0xFF55565F;
    public static final int LINE = 0xFF2A2B33;
    public static final int PANEL = 0xF20E0F14;
    public static final int CELL = 0xFF16171D;
    public static final int CELL_HOVER = 0xFF1E1F27;

    /**
     * Inclinação do corte do logo (o traço vermelho sobe ~60°): deslocamento x por unidade de y.
     */
    public static final float SLANT = 0.57f;

    // Cantos para chanfrar.
    public static final int TL = 1;
    public static final int TR = 2;
    public static final int BR = 4;
    public static final int BL = 8;
    public static final int ALL = 15;

    /** Contorno de um retângulo com os cantos escolhidos cortados a 45°. */
    public static float[] chamferPath(float x, float y, float w, float h, float c, int corners) {
        c = Math.max(0, Math.min(c, Math.min(w, h) / 2));
        float[] out = new float[16];
        int n = 0;
        // Sentido horário, começando em cima à esquerda.
        if ((corners & TL) != 0) {
            out[n++] = x;
            out[n++] = y + c;
            out[n++] = x + c;
            out[n++] = y;
        } else {
            out[n++] = x;
            out[n++] = y;
        }
        if ((corners & TR) != 0) {
            out[n++] = x + w - c;
            out[n++] = y;
            out[n++] = x + w;
            out[n++] = y + c;
        } else {
            out[n++] = x + w;
            out[n++] = y;
        }
        if ((corners & BR) != 0) {
            out[n++] = x + w;
            out[n++] = y + h - c;
            out[n++] = x + w - c;
            out[n++] = y + h;
        } else {
            out[n++] = x + w;
            out[n++] = y + h;
        }
        if ((corners & BL) != 0) {
            out[n++] = x + c;
            out[n++] = y + h;
            out[n++] = x;
            out[n++] = y + h - c;
        } else {
            out[n++] = x;
            out[n++] = y + h;
        }
        float[] p = new float[n];
        System.arraycopy(out, 0, p, 0, n);
        return p;
    }

    /** Retângulo chanfrado preenchido. */
    public static void chamfer(
            Renderer2D r, float x, float y, float w, float h, float c, int corners, int argb) {
        if (w <= 0 || h <= 0 || (argb >>> 24) == 0) {
            return;
        }
        r.fillPoly(chamferPath(x, y, w, h, c, corners), argb);
    }

    /** Retângulo chanfrado com degradê de cima para baixo. */
    public static void chamferV(
            Renderer2D r,
            float x,
            float y,
            float w,
            float h,
            float c,
            int corners,
            int top,
            int bottom) {
        if (w <= 0 || h <= 0) {
            return;
        }
        float[] p = chamferPath(x, y, w, h, c, corners);
        int[] cols = new int[p.length / 2];
        for (int i = 0; i < cols.length; i++) {
            cols[i] = Fx.mix(top, bottom, (p[i * 2 + 1] - y) / h);
        }
        r.fillPoly(p, cols);
    }

    /** Contorno (linha de {@code t} px) de um polígono convexo. */
    public static void stroke(Renderer2D r, float[] p, float t, int argb) {
        if ((argb >>> 24) == 0) {
            return;
        }
        int n = p.length / 2;
        // Centro, para saber para que lado fica o "dentro".
        float cx = 0;
        float cy = 0;
        for (int i = 0; i < n; i++) {
            cx += p[i * 2];
            cy += p[i * 2 + 1];
        }
        cx /= n;
        cy /= n;
        for (int i = 0; i < n; i++) {
            float ax = p[i * 2];
            float ay = p[i * 2 + 1];
            float bx = p[((i + 1) % n) * 2];
            float by = p[((i + 1) % n) * 2 + 1];
            float dx = bx - ax;
            float dy = by - ay;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 0.01f) {
                continue;
            }
            float nx = -dy / len * t;
            float ny = dx / len * t;
            // Normal apontando para dentro.
            float mx = (ax + bx) / 2;
            float my = (ay + by) / 2;
            if ((cx - mx) * nx + (cy - my) * ny < 0) {
                nx = -nx;
                ny = -ny;
            }
            r.fillPoly(new float[] {ax, ay, bx, by, bx + nx, by + ny, ax + nx, ay + ny}, argb);
        }
    }

    /** Contorno de um retângulo chanfrado. */
    public static void chamferStroke(
            Renderer2D r, float x, float y, float w, float h, float c, int corners, int argb) {
        stroke(r, chamferPath(x, y, w, h, c, corners), 1, argb);
    }

    /**
     * O corte do logo: barra inclinada, de baixo à esquerda para cima à direita, com o centro em
     * (cx, cy).
     */
    public static void slash(Renderer2D r, float cx, float cy, float len, float t, int argb) {
        float hy = len / 2 * 0.87f;
        float hx = len / 2 * 0.5f;
        float ox = t / 2;
        r.fillPoly(
                new float[] {
                    cx - hx - ox,
                    cy + hy,
                    cx + hx - ox,
                    cy - hy,
                    cx + hx + ox,
                    cy - hy,
                    cx - hx + ox,
                    cy + hy
                },
                argb);
    }

    /** Paralelogramo inclinado como o corte (lados esquerdo e direito na diagonal). */
    public static void slanted(Renderer2D r, float x, float y, float w, float h, int argb) {
        float k = h * SLANT;
        r.fillPoly(new float[] {x + k, y, x + w, y, x + w - k, y + h, x, y + h}, argb);
    }

    /** Paralelogramo com degradê da esquerda para a direita. */
    public static void slantedH(
            Renderer2D r, float x, float y, float w, float h, int left, int right) {
        float k = h * SLANT;
        r.fillPoly(
                new float[] {x + k, y, x + w, y, x + w - k, y + h, x, y + h},
                new int[] {left, right, right, left});
    }

    /** Listras diagonais finas (textura de fundo) dentro de um retângulo. */
    public static void stripes(
            Renderer2D r, float x, float y, float w, float h, float gap, float t, int argb) {
        r.scissor(x, y, w, h);
        float k = h * SLANT;
        for (float sx = x - k; sx < x + w + k; sx += gap) {
            r.fillPoly(new float[] {sx + k, y, sx + k + t, y, sx + t, y + h, sx, y + h}, argb);
        }
        r.endScissor();
    }

    /** Título de seção: corte vermelho + texto em caixa alta espaçado. */
    public static float label(Renderer2D r, String text, float x, float y, float size, int argb) {
        slash(
                r,
                x + 2,
                y + size / 2,
                size * 1.25f,
                Math.max(1.2f, size * 0.22f),
                Fx.fade(RED, a(argb)));
        float w = Fx.spacedWidth(r, text.toUpperCase(java.util.Locale.ROOT), size, size * 0.3f);
        Fx.drawSpaced(
                r,
                text.toUpperCase(java.util.Locale.ROOT),
                x + size + 2,
                y,
                argb,
                size,
                size * 0.3f);
        return x + size + 2 + w;
    }

    /**
     * Painel padrão das telas: fundo escuro chanfrado em dois cantos, borda fina, faixa vermelha no
     * canto cortado e listras bem leves.
     */
    public static void panel(Renderer2D r, float x, float y, float w, float h, float alpha) {
        float c = 10;
        Rx.chamfer(r, x, y, w, h, c, TL | BR, Fx.fade(PANEL, alpha));
        stripes(r, x, y, w, h, 7, 1, Fx.fade(0x05FFFFFF, alpha));
        chamferStroke(r, x, y, w, h, c, TL | BR, Fx.fade(LINE, alpha));
        // Cantos cortados acesos.
        r.fillPoly(
                new float[] {x, y + c, x + c, y, x + c + 3, y, x, y + c + 3}, Fx.fade(RED, alpha));
        r.fillPoly(
                new float[] {
                    x + w, y + h - c, x + w - c, y + h, x + w - c - 3, y + h, x + w, y + h - c - 3
                },
                Fx.fade(RED, alpha));
    }

    /** Cabeçalho de tela: logo pequeno, título grande e subtítulo. */
    public static void header(
            Renderer2D r, float x, float y, String title, String subtitle, float alpha) {
        r.drawImage("brand/symbol", x, y, 15 * 233f / 256f, 15, Fx.fade(0xFFFFFFFF, alpha));
        float tx = x + 20;
        r.fillRect(tx - 1, y + 1, 1, 13, Fx.fade(LINE, alpha));
        Fx.drawSpaced(
                r,
                title.toUpperCase(java.util.Locale.ROOT),
                tx + 6,
                y + 1,
                Fx.fade(WHITE, alpha),
                11,
                2.2f);
        if (subtitle != null && !subtitle.isEmpty()) {
            r.drawSmooth(subtitle, tx + 6, y + 15, Fx.fade(MUTED, alpha), 6, false);
        }
    }

    private static float a(int argb) {
        return ((argb >>> 24) & 0xFF) / 255f;
    }

    /** Quebra o texto em linhas que cabem em {@code max} (fonte suave). */
    public static java.util.List<String> wrap(
            Renderer2D r, String text, float max, float size, boolean bold) {
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && r.smoothWidth(test, size, bold) > max) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(test);
            }
        }
        if (line.length() > 0) {
            out.add(line.toString());
        }
        return out;
    }

    /**
     * Interruptor da Rixs: trilho inclinado (o corte do logo) e um bloco branco que desliza; fica
     * vermelho quando ligado. {@code on} vai de 0 a 1 (animado por quem chama).
     */
    public static void toggle(Renderer2D r, float x, float y, float w, float h, float on, float a) {
        int track = Fx.mix(0xFF26272F, RED_DEEP, on);
        slantedH(r, x, y, w, h, Fx.fade(track, a), Fx.fade(Fx.mix(0xFF2E2F38, RED, on), a));
        float kw = w * 0.46f;
        float kx = x + 1.5f + (w - kw - 3) * on;
        slanted(r, kx, y + 1.5f, kw, h - 3, Fx.fade(Fx.mix(0xFF8A8B96, 0xFFFFFFFF, on), a));
    }
}
