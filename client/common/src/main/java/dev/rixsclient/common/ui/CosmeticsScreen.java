package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.modules.CosmeticsModule;
import dev.rixsclient.render.Renderer2D;
import java.util.HashMap;
import java.util.Map;

/** Cosméticos dentro do jogo: abas (capas, chapéus, asas, auras), cards e prévia do personagem. */
public final class CosmeticsScreen extends UiScreen {
    /** O que só o adaptador do jogo sabe fazer. */
    public interface Actions {
        /** Desenha o seu personagem (devolve false se não houver um mundo aberto). */
        boolean drawPlayer(float x, float y, float size, float mouseX, float mouseY);
    }

    private static final String[] TABS = {"cape", "hat", "wings", "aura"};
    private static final String[] TAB_ICONS = {
        "cos/asas", "cos/cartola", "cos/asas", "cos/aura_estrelas"
    };
    private final RixsCore core;
    private final Actions actions;
    private final UiScreen back;
    private final Map<String, float[]> anim = new HashMap<>();
    private int tab;
    private long opened;
    private long changed;
    private long last = Fx.now();
    private float px;
    private float py;
    private float pw;
    private float ph;
    private float card = 52;
    private static final float GAP = 6;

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

    @Override
    protected void layout() {
        opened = Fx.now();
        pw = Math.min(width - 16, 460);
        ph = Math.min(height - 16, 280);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        widgets.add(
                new Button(() -> t("menu.back"), true, () -> host.open(back))
                        .bounds(px + 12, py + ph - 26, 110, 16));
    }

    private float gridX() {
        return px + 140;
    }

    private float gridW() {
        return pw - 152;
    }

    private int cols() {
        // Pelo menos 5 por linha (os cards diminuem em telas pequenas).
        card = Math.min(52, (gridW() - 4 * GAP) / 5f);
        return Math.max(1, (int) ((gridW() + GAP) / (card + GAP)));
    }

    private float tabY(int i) {
        return py + 56 + i * 20;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 320));
        r.fillRect(0, 0, width, height, Fx.fade(0x88000000, p));
        r.push();
        r.translate(0, (1 - p) * 10);
        r.drawGlow(px + pw / 2, py + ph / 2, pw * 0.7f, Fx.fade(0x26FF2D55, p));
        r.drawNineSlice("ui/sprites/panel", px, py, pw, ph, 30, 12, Fx.fade(0xFFFFFFFF, p));
        r.drawImage("ui/cosmetics", px + 12, py + 12, 14, 14, Theme.ACCENT);
        r.drawSmooth(t("cosmetics.title"), px + 31, py + 11, 0xFFFFFFFF, 13, true);
        r.drawImage("ui/sprites/glow_line", px + 12, py + 33, 110, 2);

        // Prévia do personagem (coluna da esquerda).
        float prevX = px + 12;
        float prevY = py + 44;
        r.drawNineSlice("ui/sprites/card", prevX, prevY, 116, ph - 78, 24, 8, 0xFFFFFFFF);
        r.drawGlow(prevX + 58, prevY + (ph - 78) * 0.55f, 60, 0x33FF2D55);
        if (!actions.drawPlayer(prevX + 58, prevY + ph - 90, 48, mx, my)) {
            r.drawSmoothCentered(
                    t("cosmetics.noPreview"), prevX + 58, prevY + 60, 0xFF8A8A95, 6.5f, false);
        }

        // Abas.
        measure(r);
        for (int i = 0; i < TABS.length; i++) {
            float ty = tabY(i);
            float tx = gridX();
            boolean sel = i == tab;
            float tw = r.smoothWidth(t("cosmetics.tab." + TABS[i]), 7.5f, true) + 26;
            float x = tx + sumTabs(r, i);
            r.drawNineSlice(
                    sel ? "ui/sprites/switch_on" : "ui/sprites/chip",
                    x,
                    py + 40,
                    tw,
                    16,
                    20,
                    8,
                    0xFFFFFFFF);
            r.drawImage(TAB_ICONS[i], x + 5, py + 43, 10, 10);
            r.drawSmooth(t("cosmetics.tab." + TABS[i]), x + 18, py + 44, 0xFFFFFFFF, 7.5f, true);
        }

        // Cards.
        String[] items = items();
        String sel = cos().selected(TABS[tab]);
        float top = py + 64;
        for (int i = 0; i < items.length; i++) {
            float cx = gridX() + (i % cols()) * (card + GAP);
            float cy = top + (i / cols()) * (card + GAP + 8);
            if (cy + card > py + ph - 8) {
                continue;
            }
            String id = items[i];
            float[] a = anim.computeIfAbsent(TABS[tab] + id, k -> new float[1]);
            boolean hov = mx >= cx && mx < cx + card && my >= cy && my < cy + card;
            a[0] = Fx.approach(a[0], hov ? 1 : 0, dt, 14);
            boolean on = id.equals(sel);
            float appear = Fx.easeOutCubic(Fx.progress(Math.max(opened, changed), i * 25L, 300));
            float lift = a[0] * 2;
            r.push();
            r.translate(0, (1 - appear) * 8 - lift);
            r.drawNineSlice(
                    on ? "ui/sprites/card_on" : hov ? "ui/sprites/card_hover" : "ui/sprites/card",
                    cx,
                    cy,
                    card,
                    card,
                    24,
                    8,
                    Fx.fade(0xFFFFFFFF, appear));
            if (on) {
                r.drawGlow(cx + card / 2, cy + card / 2, card * 0.7f, Fx.fade(0x33FF2D55, appear));
            }
            drawItemIcon(r, TABS[tab], id, cx + card / 2, cy + card / 2 - 4, appear);
            String label = t("cosmetics." + TABS[tab] + "." + id);
            String shown = label;
            while (r.smoothWidth(shown, 6, true) > card - 6 && shown.length() > 2) {
                shown = shown.substring(0, shown.length() - 1);
            }
            r.drawSmoothCentered(
                    shown, cx + card / 2, cy + card - 11, Fx.fade(0xFFFFFFFF, appear), 6, true);
            r.pop();
        }
        super.render(r, mx, my);
        r.pop();
    }

    private float sumTabs(Renderer2D r, int upTo) {
        float x = 0;
        for (int i = 0; i < upTo; i++) {
            x += r.smoothWidth(t("cosmetics.tab." + TABS[i]), 7.5f, true) + 26 + 4;
        }
        return x;
    }

    /** Ícone de cada item: a frente da capa, ou o ícone do cosmético. */
    private void drawItemIcon(Renderer2D r, String tab, String id, float cx, float cy, float a) {
        if ("none".equals(id)) {
            r.drawImage("cos/nenhum", cx - 13, cy - 13, 26, 26, Fx.fade(0xFFFFFFFF, a));
            return;
        }
        if ("cape".equals(tab)) {
            String tex = "cape/" + id;
            float frames = CosmeticsModule.capeFrames(id);
            float v1 = 17f / 32f / frames;
            r.drawImageRegion(
                    tex, cx - 9, cy - 15, 18, 30, 1f / 64f, 1f / 32f / frames, 11f / 64f, v1);
            return;
        }
        String icon;
        switch (tab) {
            case "hat":
                icon = "cos/" + id;
                break;
            case "wings":
                icon = "cos/asas";
                break;
            default:
                icon = "cos/aura_" + id;
                break;
        }
        int tint = 0xFFFFFFFF;
        if ("wings".equals(tab)) {
            tint = "dragao".equals(id) ? 0xFFB070FF : "rixs".equals(id) ? 0xFFFF2D55 : 0xFFFFFFFF;
        }
        r.drawImage(icon, cx - 14, cy - 14, 28, 28, Fx.fade(tint, a));
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        for (int i = 0; i < TABS.length; i++) {
            float x = gridX() + sumTabsCached(i);
            float tw = tabWidths[i];
            if (mx >= x && mx < x + tw && my >= py + 40 && my < py + 56) {
                tab = i;
                changed = Fx.now();
                return;
            }
        }
        String[] items = items();
        float top = py + 64;
        for (int i = 0; i < items.length; i++) {
            float cx = gridX() + (i % cols()) * (card + GAP);
            float cy = top + (i / cols()) * (card + GAP + 8);
            if (mx >= cx && mx < cx + card && my >= cy && my < cy + card) {
                select(items[i]);
                return;
            }
        }
        super.mouseClicked(mx, my, button);
    }

    private final float[] tabWidths = new float[TABS.length];

    private float sumTabsCached(int upTo) {
        float x = 0;
        for (int i = 0; i < upTo; i++) {
            x += tabWidths[i] + 4;
        }
        return x;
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

    /** Larguras das abas (calculadas no primeiro desenho). */
    public void measure(Renderer2D r) {
        for (int i = 0; i < TABS.length; i++) {
            tabWidths[i] = r.smoothWidth(t("cosmetics.tab." + TABS[i]), 7.5f, true) + 26;
        }
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == KEY_ESCAPE) {
            host.open(back);
        }
    }

    @Override
    public void onClose() {
        core.save();
    }
}
