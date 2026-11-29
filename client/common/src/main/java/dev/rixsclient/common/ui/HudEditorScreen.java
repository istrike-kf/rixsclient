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
import java.util.Map;

/**
 * Editor de HUD: arraste os elementos; eles encaixam na grade, nas bordas, no centro e nos outros
 * elementos. Rodinha muda a escala, R reseta, Ctrl+Z desfaz e Ctrl+Y refaz.
 */
public final class HudEditorScreen extends UiScreen {
    private static final int KEY_R = 19;
    private static final int KEY_Z = 44;
    private static final int KEY_Y = 21;
    private static final int KEY_LCTRL = 29;
    private static final int KEY_RCTRL = 157;
    private final RixsCore core;
    private final UiScreen back;
    private HudEditorModel model;
    private final Map<String, HudElement> elements = new HashMap<>();
    private HudElement dragging;
    private float grabX;
    private float grabY;
    private Renderer2D lastRenderer;

    public HudEditorScreen(RixsCore core, UiScreen back) {
        this.core = core;
        this.back = back;
    }

    @Override
    protected void layout() {
        Map<String, HudPosition> positions = new HashMap<>();
        elements.clear();
        for (Module m : core.modules().all()) {
            if (!m.isEnabled()) {
                continue;
            }
            for (HudElement e : m.hudElements()) {
                elements.put(e.id(), e);
                positions.put(e.id(), e.position());
            }
        }
        model = new HudEditorModel(positions, width, height);
        widgets.add(
                new Button(() -> core.lang().t("menu.done"), true, () -> host.open(back))
                        .bounds(width / 2 - 30, height / 2 - 8, 60, 16));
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
            if (mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h) {
                return e;
            }
        }
        return null;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        lastRenderer = r;
        r.fillRect(0, 0, width, height, 0x40000000);
        // Áreas que o jogo usa (hotbar e chat): evite colocar o HUD em cima.
        r.outlineRect(width / 2 - 91, height - 22, 182, 22, 0x60FF5555);
        r.outlineRect(2, height - 70, 200, 40, 0x40FF5555);
        for (HudEditorModel.Guide g : model.guides()) {
            if (dragging == null) {
                break;
            }
            if (g.vertical) {
                r.fillRect((float) g.at, 0, 1, height, 0xA0FF2E4D);
            } else {
                r.fillRect(0, (float) g.at, width, 1, 0xA0FF2E4D);
            }
        }
        HudElement hover = at(mx, my);
        for (HudElement e : elements.values()) {
            HudRenderer.render(e, r, width, height, true);
            HudEditorModel.Box b = box(e, r);
            r.outlineRect(
                    (float) b.x - 1,
                    (float) b.y - 1,
                    (float) b.w + 2,
                    (float) b.h + 2,
                    e == hover || e == dragging ? Theme.ACCENT : 0x80FFFFFF);
        }
        r.drawCenteredText(
                core.lang().t("hudEditor.help"), width / 2, height / 2 + 14, Theme.TEXT, true);
        super.render(r, mx, my);
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        HudElement e = at(mx, my);
        if (e != null && button == 0) {
            HudEditorModel.Box b = box(e, lastRenderer);
            dragging = e;
            grabX = (float) (mx - b.x);
            grabY = (float) (my - b.y);
            model.beginChange();
            return;
        }
        super.mouseClicked(mx, my, button);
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
            if (e != null) {
                model.beginChange();
                model.reset(e.id(), e.defaultPosition());
            }
        } else if (key == KEY_ESCAPE) {
            host.open(back);
        }
    }

    private float lastMouseX;
    private float lastMouseY;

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
