package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.modules.CosmeticsModule;
import dev.rixsclient.render.Renderer2D;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Armário da Rixs: o personagem grande à esquerda num pedestal com o corte do logo, categorias em
 * cima, itens em células chanfradas com ícones monocromáticos e uma faixa com o item em foco.
 */
public final class CosmeticsScreen extends UiScreen {
    /** O que só o adaptador do jogo sabe fazer. */
    public interface Actions {
        /** Desenha o seu personagem (devolve false se não houver um mundo aberto). */
        boolean drawPlayer(float x, float y, float size, float mouseX, float mouseY);
    }

    private static final String[] TABS = {"cape", "hat", "wings", "aura"};
    private final RixsCore core;
    private final Actions actions;
    private final UiScreen back;
    private final Map<String, float[]> anim = new HashMap<>();
    private final float[] tabHover = new float[TABS.length];
    private final float[] tabX = new float[TABS.length];
    private final float[] tabW = new float[TABS.length];
    private int tab;
    private long opened;
    private long changed;
    private long equippedAt;
    private long last = Fx.now();
    private float tabSlide = -1;
    private String focus;
    private float cell = 46;
    private static final float GAP = 5;

    public CosmeticsScreen(RixsCore core, Actions actions, UiScreen back) {
        this.core = core;
        this.actions = actions;
        this.back = back;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    private CosmeticsModule cos() {
        return core.cosmetics();
    }

    private String[] items() {
        switch (TABS[tab]) {
            case "cape":
                return CosmeticsModule.CAPES;
            case "hat":
                return CosmeticsModule.HATS;
            case "wings":
                return CosmeticsModule.WINGS;
            default:
                return CosmeticsModule.AURAS;
        }
    }

    // Áreas da tela.
    private float pad() {
        return Math.max(12, width * 0.04f);
    }

    private float stageW() {
        return Math.max(110, width * 0.34f);
    }

    private float gridX() {
        return pad() + stageW() + 14;
    }

    private float gridW() {
        return width - gridX() - pad();
    }

    private float tabsY() {
        return pad() + 32;
    }

    private float gridY() {
        return tabsY() + 22;
    }

    private float gridBottom() {
        return height - pad() - 38;
    }

    private int cols() {
        cell = Math.min(50, (gridW() - 4 * GAP) / 5f);
        return Math.max(1, (int) ((gridW() + GAP) / (cell + GAP)));
    }

    private float[] cellPos(int i) {
        int c = cols();
        return new float[] {gridX() + (i % c) * (cell + GAP), gridY() + (i / c) * (cell + GAP)};
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        float bh = 15;
        widgets.add(
                new SlashButton(null, () -> t("menu.back"), () -> host.open(back))
                        .primary()
                        .enter(opened, 200)
                        .bounds(pad() - bh * Rx.SLANT - 2, height - pad() - bh, 110, bh));
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 380));

        // Fundo: escurece o jogo e coloca a textura da marca.
        r.fillRect(0, 0, width, height, Fx.fade(0xE00B0C10, p));
        Rx.stripes(r, 0, 0, width, height, 9, 1, Fx.fade(0x04FFFFFF, p));
        r.fillGradient(0, 0, width, 50, Fx.fade(0x60000000, p), 0);

        // Cabeçalho.
        float hx = pad() + (1 - p) * -12;
        Rx.header(r, hx, pad(), t("cosmetics.title"), t("cosmetics.subtitle"), p);

        drawStage(r, mx, my, p);
        drawTabs(r, mx, my, dt, p);
        drawGrid(r, mx, my, dt, p);
        drawFocus(r, p);

        super.render(r, mx, my);
    }

    /** Palco do personagem: "R/" gigante ao fundo, luz vermelha e um pedestal inclinado. */
    private void drawStage(Renderer2D r, float mx, float my, float p) {
        float sx = pad();
        float sy = pad() + 32;
        float sw = stageW();
        float sh = height - sy - pad() - 22;
        float cx = sx + sw / 2;
        float in = Fx.easeOutCubic(Fx.progress(opened, 80, 600));
        Rx.chamfer(r, sx, sy, sw, sh, 12, Rx.TL | Rx.BR, Fx.fade(0xCC0E0F14, p));
        // Marca d'água e luz.
        float wm = sh * 0.8f;
        r.drawImage(
                "brand/symbol",
                cx - wm * 233f / 256f / 2,
                sy + sh * 0.08f,
                wm * 233f / 256f,
                wm,
                Fx.fade(0x0EFFFFFF, in));
        r.drawGlow(cx, sy + sh * 0.62f, sw * 0.6f, Fx.fade(0x30FF2E4D, in));
        // Pedestal: faixa inclinada com o fio vermelho.
        float fy = sy + sh - 24;
        float fw = sw * 0.72f;
        Rx.slantedH(r, cx - fw / 2, fy, fw, 7, Fx.fade(0x40FF2E4D, in), Fx.fade(0x08FF2E4D, in));
        Rx.slanted(r, cx - fw / 2, fy, fw * in, 1.5f, Fx.fade(Rx.RED, in));
        Rx.chamferStroke(r, sx, sy, sw, sh, 12, Rx.TL | Rx.BR, Fx.fade(Rx.LINE, p));
        r.fillPoly(
                new float[] {sx, sy + 12, sx + 12, sy, sx + 15, sy, sx, sy + 15},
                Fx.fade(Rx.RED, p));

        float size = Math.min(60, sh * 0.33f);
        if (!actions.drawPlayer(cx, fy + 2, size * Math.max(0.01f, in), mx, my)) {
            float ty = sy + sh * 0.45f;
            for (String line : Rx.wrap(r, t("cosmetics.noPreview"), sw - 24, 6.5f, false)) {
                r.drawSmoothCentered(line, cx, ty, Fx.fade(Rx.MUTED, p), 6.5f, false);
                ty += 9;
            }
        } else {
            String d = t("cosmetics.drag").toUpperCase(Locale.ROOT);
            float dw = Fx.spacedWidth(r, d, 5f, 1f);
            Fx.drawSpaced(r, d, cx - dw / 2, sy + sh - 12, Fx.fade(Rx.DIM, p), 5f, 1f);
        }
    }

    /** Categorias: texto espaçado; a selecionada ganha um sublinhado vermelho que desliza. */
    private void drawTabs(Renderer2D r, float mx, float my, float dt, float p) {
        float x = gridX();
        float y = tabsY();
        for (int i = 0; i < TABS.length; i++) {
            String label = t("cosmetics.tab." + TABS[i]).toUpperCase(Locale.ROOT);
            float w = Fx.spacedWidth(r, label, 7.5f, 1.8f) + 9;
            tabX[i] = x;
            tabW[i] = w;
            boolean hov = mx >= x && mx < x + w && my >= y - 4 && my < y + 14;
            tabHover[i] = Fx.approach(tabHover[i], hov ? 1 : 0, dt, 14);
            boolean sel = i == tab;
            int col = sel ? Rx.WHITE : Fx.mix(Rx.MUTED, 0xFFD8D9E0, tabHover[i]);
            r.drawSmooth(
                    String.valueOf(i + 1), x, y + 1, Fx.fade(sel ? Rx.RED : Rx.DIM, p), 5.5f, true);
            Fx.drawSpaced(r, label, x + 7, y, Fx.fade(col, p), 7.5f, 1.8f);
            x += w + 12;
        }
        // Linha base e o sublinhado que desliza até a aba atual.
        float lineY = y + 13;
        r.fillRect(gridX(), lineY, gridW(), 1, Fx.fade(Rx.LINE, p));
        float target = tabX[tab];
        tabSlide = tabSlide < 0 ? target : Fx.approach(tabSlide, target, dt, 16);
        Rx.slanted(r, tabSlide, lineY - 1, tabW[tab], 3, Fx.fade(Rx.RED, p));
        // Contador à direita.
        String count =
                t("cosmetics.count")
                        .replace("{n}", String.valueOf(items().length))
                        .toUpperCase(Locale.ROOT);
        float cw = r.smoothWidth(count, 5.5f, true);
        if (x + cw < gridX() + gridW()) {
            r.drawSmooth(count, gridX() + gridW() - cw, y + 2, Fx.fade(Rx.DIM, p), 5.5f, true);
        }
    }

    private void drawGrid(Renderer2D r, float mx, float my, float dt, float p) {
        String[] items = items();
        String sel = cos().selected(TABS[tab]);
        String hovered = null;
        int c = cols();
        for (int i = 0; i < items.length; i++) {
            float[] pos = cellPos(i);
            float x = pos[0];
            float y = pos[1];
            if (y + cell > gridBottom()) {
                continue;
            }
            String id = items[i];
            float[] a = anim.computeIfAbsent(TABS[tab] + id, k -> new float[2]);
            boolean hov = mx >= x && mx < x + cell && my >= y && my < y + cell;
            if (hov) {
                hovered = id;
            }
            boolean on = id.equals(sel);
            a[0] = Fx.approach(a[0], hov ? 1 : 0, dt, 16);
            a[1] = Fx.approach(a[1], on ? 1 : 0, dt, 12);
            long start = Math.max(opened + 120, changed);
            float appear = Fx.easeOutCubic(Fx.progress(start, (i % c + i / c) * 30L, 320));
            if (appear <= 0.001f) {
                continue;
            }
            float h = a[0];
            float s = a[1];
            r.push();
            r.translate(0, (1 - appear) * 10);
            float ch = 9;
            Rx.chamfer(
                    r,
                    x,
                    y,
                    cell,
                    cell,
                    ch,
                    Rx.TL | Rx.BR,
                    Fx.fade(Fx.mix(Fx.mix(Rx.CELL, Rx.CELL_HOVER, h), 0xFF221016, s), appear));
            if (s > 0.01f) {
                r.drawGlow(
                        x + cell / 2, y + cell / 2, cell * 0.55f, Fx.fade(0x26FF2E4D, s * appear));
            }
            Rx.chamferStroke(
                    r,
                    x,
                    y,
                    cell,
                    cell,
                    ch,
                    Rx.TL | Rx.BR,
                    Fx.fade(Fx.mix(Fx.mix(Rx.LINE, 0xFF4A4B55, h), Rx.RED, s), appear));
            if (s > 0.01f) {
                // Canto aceso + corte de "equipado".
                r.fillPoly(
                        new float[] {x, y + ch, x + ch, y, x + ch + 3, y, x, y + ch + 3},
                        Fx.fade(Rx.RED, s * appear));
                Rx.slash(r, x + cell - 7, y + 7, 7, 1.6f, Fx.fade(Rx.RED, s * appear));
            }
            drawItemIcon(r, TABS[tab], id, x + cell / 2, y + cell / 2 - 4 - h, appear, s);
            String shown = t("cosmetics." + TABS[tab] + "." + id);
            if (r.smoothWidth(shown, 5.5f, true) > cell - 6) {
                while (r.smoothWidth(shown + "…", 5.5f, true) > cell - 6 && shown.length() > 2) {
                    shown = shown.substring(0, shown.length() - 1);
                }
                shown += "…";
            }
            r.drawSmoothCentered(
                    shown,
                    x + cell / 2,
                    y + cell - 10,
                    Fx.fade(Fx.mix(0xFFB4B5BE, Rx.WHITE, Math.max(h, s)), appear),
                    5.5f,
                    true);
            r.pop();
        }
        focus = hovered != null ? hovered : sel;
    }

    /** Faixa de baixo: o item em foco em letras grandes e se está equipado. */
    private void drawFocus(Renderer2D r, float p) {
        if (focus == null) {
            return;
        }
        float x = gridX();
        float y = gridBottom() + 4;
        boolean on = focus.equals(cos().selected(TABS[tab]));
        r.fillRect(x, y, gridW(), 1, Fx.fade(Rx.LINE, p));
        String cat = t("cosmetics.tab." + TABS[tab]).toUpperCase(Locale.ROOT);
        Fx.drawSpaced(r, cat, x, y + 6, Fx.fade(Rx.RED, p), 5.5f, 1.6f);
        r.drawSmooth(
                t("cosmetics." + TABS[tab] + "." + focus),
                x,
                y + 14,
                Fx.fade(Rx.WHITE, p),
                12,
                true);
        String state =
                (on ? t("cosmetics.equipped") : t("cosmetics.equip")).toUpperCase(Locale.ROOT);
        float sw = Fx.spacedWidth(r, state, 5.5f, 1.4f) + 20;
        float sx = x + gridW() - sw;
        float sy = y + 12;
        if (on) {
            float pulse = Fx.easeOutCubic(Fx.progress(equippedAt, 0, 400));
            Rx.slanted(r, sx, sy, sw, 13, Fx.fade(Rx.RED_DEEP, p));
            if (pulse < 1) {
                Rx.slanted(r, sx, sy, sw, 13, Fx.fade(0xFFFFFFFF, (1 - pulse) * 0.6f));
            }
        } else {
            float k = 13 * Rx.SLANT;
            Rx.stroke(
                    r,
                    new float[] {sx + k, sy, sx + sw, sy, sx + sw - k, sy + 13, sx, sy + 13},
                    1,
                    Fx.fade(0xFF3A3B44, p));
        }
        Fx.drawSpaced(r, state, sx + 10, sy + 4, Fx.fade(on ? Rx.WHITE : Rx.MUTED, p), 5.5f, 1.4f);
    }

    /** Ícone de cada item: a frente da capa, ou o ícone monocromático do cosmético. */
    private void drawItemIcon(
            Renderer2D r, String tab, String id, float cx, float cy, float a, float sel) {
        if ("none".equals(id)) {
            r.drawImage("cosm/nenhum", cx - 9, cy - 9, 18, 18, Fx.fade(0x80FFFFFF, a));
            return;
        }
        if ("cape".equals(tab)) {
            String tex = "cape/" + id;
            int frames = CosmeticsModule.capeFrames(id);
            long frame = frames > 1 ? (Fx.now() / 120) % frames : 0;
            float v0 = (1f / 32f + frame) / frames;
            float v1 = (17f / 32f + frame) / frames;
            r.drawImageRegion(tex, cx - 8, cy - 13, 16, 26, 1f / 64f, v0, 11f / 64f, v1);
            return;
        }
        String icon;
        switch (tab) {
            case "hat":
                icon = "cosm/" + id;
                break;
            case "wings":
                icon = "cosm/asas";
                break;
            default:
                icon = "cosm/aura_" + id;
                break;
        }
        r.drawImage(
                icon, cx - 11, cy - 11, 22, 22, Fx.fade(Fx.mix(0xFFFFFFFF, 0xFFFFC4CC, sel), a));
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        for (int i = 0; i < TABS.length; i++) {
            if (mx >= tabX[i] && mx < tabX[i] + tabW[i] && my >= tabsY() - 4 && my < tabsY() + 14) {
                if (tab != i) {
                    tab = i;
                    changed = Fx.now();
                }
                return;
            }
        }
        String[] items = items();
        for (int i = 0; i < items.length; i++) {
            float[] pos = cellPos(i);
            if (pos[1] + cell > gridBottom()) {
                continue;
            }
            if (mx >= pos[0] && mx < pos[0] + cell && my >= pos[1] && my < pos[1] + cell) {
                select(items[i]);
                equippedAt = Fx.now();
                return;
            }
        }
        super.mouseClicked(mx, my, button);
    }

    private void select(String id) {
        switch (TABS[tab]) {
            case "cape":
                cos().setCape(id);
                break;
            case "hat":
                cos().setHat(id);
                break;
            case "wings":
                cos().setWings(id);
                break;
            default:
                cos().setAura(id);
                break;
        }
        core.save();
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == KEY_ESCAPE) {
            host.open(back);
        } else if (c >= '1' && c < '1' + TABS.length) {
            tab = c - '1';
            changed = Fx.now();
        }
    }

    @Override
    public void onClose() {
        core.save();
    }
}
