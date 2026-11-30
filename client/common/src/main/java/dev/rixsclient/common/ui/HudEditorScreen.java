package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.hud.HudEditorModel;
import dev.rixsclient.common.hud.HudElement;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.hud.HudRenderer;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.render.Renderer2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Editor de HUD da Rixs: grade leve, cada elemento com cantos marcados e o nome do módulo no hover,
 * linhas de encaixe vermelhas, áreas do jogo (hotbar e chat) hachuradas e uma barra de ferramentas
 * no elemento selecionado (tamanho, resetar, configurar, esconder). Rodinha muda a escala, R
 * reseta, Ctrl+Z desfaz, Ctrl+Y refaz e Shift solta o encaixe.
 */
public final class HudEditorScreen extends UiScreen {
    private static final int KEY_R = 19;
    private static final int KEY_Z = 44;
    private static final int KEY_Y = 21;
    private static final int KEY_LCTRL = 29;
    private static final int KEY_RCTRL = 157;
    private static final float TOOL_H = 14;
    private final RixsCore core;
    private final UiScreen back;
    private HudEditorModel model;
    private final Map<String, HudElement> elements = new HashMap<>();
    private final Map<String, Module> owners = new HashMap<>();
    private final Map<String, float[]> anim = new HashMap<>();
    private HudElement dragging;
    private HudElement selected;
    private float grabX;
    private float grabY;
    private Renderer2D lastRenderer;
    private long opened;
    private long last = Fx.now();
    private float lastMouseX;
    private float lastMouseY;

    public HudEditorScreen(RixsCore core, UiScreen back) {
        this.core = core;
        this.back = back;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        Map<String, HudPosition> positions = new HashMap<>();
        elements.clear();
        owners.clear();
        for (Module m : core.modules().all()) {
            if (!m.isEnabled()) {
                continue;
            }
            for (HudElement e : m.hudElements()) {
                elements.put(e.id(), e);
                owners.put(e.id(), m);
                positions.put(e.id(), e.position());
            }
        }
        if (selected != null && !elements.containsKey(selected.id())) {
            selected = null;
        }
        model = new HudEditorModel(positions, width, height);
        // Doca no topo: módulos e pronto.
        float dw = 200;
        float dx = width / 2 - dw / 2;
        widgets.add(
                new Button(() -> t("mainmenu.modsShort"), false, core::openMenu)
                        .bounds(dx + 8, 22, 88, 15));
        widgets.add(
                new Button(() -> t("menu.done"), true, () -> host.open(back))
                        .bounds(dx + dw - 96, 22, 88, 15));
    }

    private HudEditorModel.Box box(HudElement e, Renderer2D r) {
        HudPosition p = e.position();
        double w = e.width(r) * p.scale;
        double h = e.height(r) * p.scale;
        return new HudEditorModel.Box(e.id(), p.x(width, w), p.y(height, h), w, h);
    }

    private List<HudEditorModel.Box> boxes(Renderer2D r) {
        List<HudEditorModel.Box> out = new ArrayList<>();
        for (HudElement e : elements.values()) {
            out.add(box(e, r));
        }
        return out;
    }

    private HudElement at(float mx, float my) {
        if (lastRenderer == null) {
            return null;
        }
        for (HudElement e : elements.values()) {
            HudEditorModel.Box b = box(e, lastRenderer);
            if (mx >= b.x - 2 && mx < b.x + b.w + 2 && my >= b.y - 2 && my < b.y + b.h + 2) {
                return e;
            }
        }
        return null;
    }

    private String name(HudElement e) {
        Module m = owners.get(e.id());
        return m == null ? e.id() : t(m.nameKey());
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        lastRenderer = r;
        lastMouseX = mx;
        lastMouseY = my;
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 300));

        // Fundo: escurece e desenha uma grade leve com o centro marcado.
        r.fillRect(0, 0, width, height, Fx.fade(0x66000000, p));
        int grid = Fx.fade(0x12FFFFFF, p);
        for (float gx = 0; gx < width; gx += 20) {
            r.fillRect(gx, 0, 1, height, grid);
        }
        for (float gy = 0; gy < height; gy += 20) {
            r.fillRect(0, gy, width, 1, grid);
        }
        r.fillRect(width / 2, 0, 1, height, Fx.fade(0x18FF2E4D, p));
        r.fillRect(0, height / 2, width, 1, Fx.fade(0x18FF2E4D, p));

        // Áreas do jogo: hotbar e chat (evite colocar o HUD em cima).
        reserved(r, width / 2 - 91, height - 22, 182, 22, "HOTBAR", p);
        reserved(r, 2, height - 70, 200, 40, "CHAT", p);

        // Linhas de encaixe.
        if (dragging != null) {
            for (HudEditorModel.Guide g : model.guides()) {
                if (g.vertical) {
                    r.fillRect((float) g.at - 0.5f, 0, 1, height, 0xE6FF2E4D);
                } else {
                    r.fillRect(0, (float) g.at - 0.5f, width, 1, 0xE6FF2E4D);
                }
            }
        }

        HudElement hover = dragging != null ? dragging : at(mx, my);
        for (HudElement e : elements.values()) {
            HudRenderer.render(e, r, width, height, true);
            HudEditorModel.Box b = box(e, r);
            float[] a = anim.computeIfAbsent(e.id(), k -> new float[1]);
            boolean hot = e == hover || e == selected;
            a[0] = Fx.approach(a[0], hot ? 1 : 0, dt, 16);
            drawFrame(r, e, (float) b.x, (float) b.y, (float) b.w, (float) b.h, a[0], p);
        }
        drawDock(r, p);
        super.render(r, mx, my);
        if (selected != null && dragging == null) {
            drawToolbar(r, selected, mx, my);
        }
    }

    private void reserved(Renderer2D r, float x, float y, float w, float h, String label, float p) {
        r.fillRect(x, y, w, h, Fx.fade(0x14FF2E4D, p));
        Rx.stripes(r, x, y, w, h, 6, 1, Fx.fade(0x18FF2E4D, p));
        r.outlineRect(x, y, w, h, Fx.fade(0x40FF2E4D, p));
        r.drawSmooth(label, x + 3, y + 2, Fx.fade(0x80FF6B80, p), 5, true);
    }

    /** Moldura do elemento: cantos marcados; no hover, borda vermelha e o nome do módulo. */
    private void drawFrame(
            Renderer2D r, HudElement e, float x, float y, float w, float h, float hot, float p) {
        x -= 1.5f;
        y -= 1.5f;
        w += 3;
        h += 3;
        if (hot > 0.01f) {
            r.fillRect(x, y, w, h, Fx.fade(0x1AFF2E4D, hot * p));
            r.outlineRect(x, y, w, h, Fx.fade(Rx.RED, hot * p));
        } else {
            r.outlineRect(x, y, w, h, Fx.fade(0x26FFFFFF, p));
        }
        // Cantos.
        int c = Fx.fade(Fx.mix(0xB0FFFFFF, Rx.RED, hot), p);
        float k = 4;
        r.fillRect(x, y, k, 1, c);
        r.fillRect(x, y, 1, k, c);
        r.fillRect(x + w - k, y, k, 1, c);
        r.fillRect(x + w - 1, y, 1, k, c);
        r.fillRect(x, y + h - 1, k, 1, c);
        r.fillRect(x, y + h - k, 1, k, c);
        r.fillRect(x + w - k, y + h - 1, k, 1, c);
        r.fillRect(x + w - 1, y + h - k, 1, k, c);
        // Nome do módulo e escala.
        if (hot > 0.01f) {
            String label =
                    name(e).toUpperCase(Locale.ROOT)
                            + "  "
                            + Math.round(e.position().scale * 100)
                            + "%";
            float lw = r.smoothWidth(label, 5.5f, true) + 12;
            float ly = y - 11 < 2 ? y + h + 2 : y - 11;
            Rx.slanted(r, x, ly, lw, 9, Fx.fade(Rx.RED_DEEP, hot * p));
            r.drawSmooth(label, x + 6, ly + 1.5f, Fx.fade(Rx.WHITE, hot * p), 5.5f, true);
        }
    }

    // Barra de ferramentas do selecionado: [ − ] 100% [ + ] [ resetar ] [ configurar ] [ esconder ]
    private static final String[] TOOLS = {"minus", "plus", "reset", "settings", "hide"};

    private float[] toolbarPos(HudElement e) {
        HudEditorModel.Box b = box(e, lastRenderer);
        float tw = toolbarWidth();
        float tx = (float) Math.max(2, Math.min(width - tw - 2, b.x));
        float ty = (float) (b.y + b.h + 4);
        if (ty + TOOL_H > height - 2) {
            ty = (float) (b.y - TOOL_H - 14);
        }
        return new float[] {tx, ty};
    }

    private float toolbarWidth() {
        return 14 * 2 + 26 + 3 * 46 + 6 * 3;
    }

    /** Posição x de cada botão da barra. */
    private float toolX(int i, float tx) {
        switch (i) {
            case 0:
                return tx + 3;
            case 1:
                return tx + 3 + 14 + 26;
            default:
                return tx + 3 + 14 + 26 + 14 + 3 + (i - 2) * 49;
        }
    }

    private float toolW(int i) {
        return i < 2 ? 14 : 46;
    }

    private void drawToolbar(Renderer2D r, HudElement e, float mx, float my) {
        float[] pos = toolbarPos(e);
        float tx = pos[0];
        float ty = pos[1];
        float tw = toolbarWidth();
        Rx.chamfer(r, tx, ty, tw, TOOL_H + 4, 4, Rx.TL | Rx.BR, 0xF20E0F14);
        Rx.chamferStroke(r, tx, ty, tw, TOOL_H + 4, 4, Rx.TL | Rx.BR, Rx.LINE);
        String pct = Math.round(e.position().scale * 100) + "%";
        r.drawSmoothCentered(pct, tx + 3 + 14 + 13, ty + 6, Rx.WHITE, 6, true);
        String[] labels = {
            "-", "+", t("hudEditor.reset"), t("hudEditor.settings"), t("hudEditor.hide")
        };
        for (int i = 0; i < TOOLS.length; i++) {
            float bx = toolX(i, tx);
            float bw = toolW(i);
            float by = ty + 2;
            boolean hov = mx >= bx && mx < bx + bw && my >= by && my < by + TOOL_H;
            Rx.chamfer(
                    r,
                    bx,
                    by,
                    bw,
                    TOOL_H,
                    3,
                    Rx.TL | Rx.BR,
                    hov ? (i == 4 ? Rx.RED_DEEP : 0xFF2A2B33) : 0xFF1A1B21);
            String l = labels[i];
            float size = i < 2 ? 8 : 5.5f;
            r.drawSmoothCentered(
                    i < 2 ? l : l.toUpperCase(Locale.ROOT),
                    bx + bw / 2,
                    by + (TOOL_H - size) / 2 - 0.5f,
                    hov ? Rx.WHITE : 0xFFC8C9D0,
                    size,
                    true);
        }
    }

    /** Doca do topo: título, botões e a dica. */
    private void drawDock(Renderer2D r, float p) {
        float dw = 200;
        float dx = width / 2 - dw / 2;
        float dy = 6 - (1 - p) * 20;
        Rx.chamfer(r, dx, dy, dw, 36, 7, Rx.TL | Rx.BR, Fx.fade(0xF00E0F14, p));
        Rx.chamferStroke(r, dx, dy, dw, 36, 7, Rx.TL | Rx.BR, Fx.fade(Rx.LINE, p));
        r.fillPoly(
                new float[] {dx, dy + 7, dx + 7, dy, dx + 10, dy, dx, dy + 10}, Fx.fade(Rx.RED, p));
        String title = t("hudEditor.title").toUpperCase(Locale.ROOT);
        float tw = Fx.spacedWidth(r, title, 6.5f, 1.8f);
        Fx.drawSpaced(r, title, width / 2 - tw / 2, dy + 5, Fx.fade(Rx.WHITE, p), 6.5f, 1.8f);
        String help = t("hudEditor.help");
        float hw = r.smoothWidth(help, 5.5f, false) + 16;
        Rx.chamfer(
                r, width / 2 - hw / 2, dy + 40, hw, 11, 3, Rx.TL | Rx.BR, Fx.fade(0xC00E0F14, p));
        r.drawSmoothCentered(help, width / 2, dy + 42.5f, Fx.fade(0xFFB4B5BE, p), 5.5f, false);
    }

    // ---------------------------------------------------------------- entrada

    @Override
    public void mouseClicked(float mx, float my, int button) {
        if (selected != null && lastRenderer != null && button == 0) {
            float[] pos = toolbarPos(selected);
            for (int i = 0; i < TOOLS.length; i++) {
                float bx = toolX(i, pos[0]);
                float by = pos[1] + 2;
                if (mx >= bx && mx < bx + toolW(i) && my >= by && my < by + TOOL_H) {
                    tool(i);
                    return;
                }
            }
        }
        for (Widget w : widgets) {
            if (w.hovered(mx, my)) {
                super.mouseClicked(mx, my, button);
                return;
            }
        }
        HudElement e = at(mx, my);
        if (e != null && button == 0) {
            HudEditorModel.Box b = box(e, lastRenderer);
            dragging = e;
            selected = e;
            grabX = (float) (mx - b.x);
            grabY = (float) (my - b.y);
            model.beginChange();
            return;
        }
        if (e != null && button == 1) {
            openSettings(e);
            return;
        }
        selected = null;
        super.mouseClicked(mx, my, button);
    }

    private void tool(int i) {
        HudElement e = selected;
        switch (TOOLS[i]) {
            case "minus":
                model.beginChange();
                model.scale(e.id(), -0.1);
                break;
            case "plus":
                model.beginChange();
                model.scale(e.id(), 0.1);
                break;
            case "reset":
                model.beginChange();
                model.reset(e.id(), e.defaultPosition());
                break;
            case "settings":
                openSettings(e);
                break;
            default:
                Module m = owners.get(e.id());
                if (m != null) {
                    m.setEnabled(false);
                    core.save();
                }
                selected = null;
                widgets.clear();
                layout();
                break;
        }
    }

    private void openSettings(HudElement e) {
        Module m = owners.get(e.id());
        if (m != null) {
            host.open(new ModuleSettingsScreen(core, m, this));
        }
    }

    @Override
    public void mouseDragged(float mx, float my, int button) {
        if (dragging != null && lastRenderer != null) {
            HudEditorModel.Box b = box(dragging, lastRenderer);
            model.setSnapping(!core.game().isKeyDown(42) && !core.game().isKeyDown(54));
            model.drag(b, mx - grabX, my - grabY, boxes(lastRenderer));
        }
    }

    @Override
    public void mouseReleased(float mx, float my, int button) {
        dragging = null;
        model.guides().clear();
    }

    @Override
    public void scrolled(float mx, float my, int amount) {
        HudElement e = at(mx, my);
        if (e == null) {
            e = selected;
        }
        if (e != null) {
            model.beginChange();
            model.scale(e.id(), amount > 0 ? 0.1 : -0.1);
        }
    }

    @Override
    public void keyTyped(char c, int key) {
        boolean ctrl = core.game().isKeyDown(KEY_LCTRL) || core.game().isKeyDown(KEY_RCTRL);
        if (ctrl && key == KEY_Z) {
            model.undo();
        } else if (ctrl && key == KEY_Y) {
            model.redo();
        } else if (key == KEY_R && lastRenderer != null) {
            HudElement e = at(lastMouseX, lastMouseY);
            if (e == null) {
                e = selected;
            }
            if (e != null) {
                model.beginChange();
                model.reset(e.id(), e.defaultPosition());
            }
        } else if (key == KEY_ESCAPE) {
            host.open(back);
        }
    }

    /** O adaptador avisa a posição do mouse (para o atalho R). */
    public void mouseMoved(float mx, float my) {
        lastMouseX = mx;
        lastMouseY = my;
    }

    @Override
    public void onClose() {
        core.save();
    }
}
