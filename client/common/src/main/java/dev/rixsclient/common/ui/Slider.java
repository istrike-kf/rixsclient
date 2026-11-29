package dev.rixsclient.common.ui;

import dev.rixsclient.common.setting.NumberSetting;
import dev.rixsclient.render.Renderer2D;

public final class Slider extends Widget {
    private final String label;
    private final NumberSetting setting;
    private boolean dragging;

    public Slider(String label, NumberSetting setting) {
        this.label = label;
        this.setting = setting;
    }

    private String valueText() {
        double v = setting.get();
        String n =
                setting.step() >= 1
                        ? String.valueOf(Math.round(v))
                        : String.format(java.util.Locale.ROOT, "%.2f", v);
        return n + setting.unit();
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        r.drawText(label, x, y, Theme.TEXT, false);
        String v = valueText();
        r.drawText(v, x + w - r.textWidth(v), y, Theme.MUTED, false);
        float ty = y + r.fontHeight() + 4;
        r.fillRoundedRect(x, ty, w, 4, 2, Theme.SURFACE3);
        float fw = (float) (w * setting.fraction());
        r.fillRoundedRect(x, ty, Math.max(4, fw), 4, 2, Theme.ACCENT_STRONG);
        r.fillRoundedRect(x + fw - 4, ty - 3, 8, 10, 3, 0xFFFFFFFF);
    }

    private void update(float mx) {
        setting.setFraction((mx - x) / w);
    }

    @Override
    public boolean mouseClicked(float mx, float my, int button) {
        if (button == 0 && hovered(mx, my)) {
            dragging = true;
            update(mx);
            return true;
        }
        return false;
    }

    @Override
    public void mouseDragged(float mx, float my, int button) {
        if (dragging) {
            update(mx);
        }
    }

    @Override
    public void mouseReleased(float mx, float my, int button) {
        dragging = false;
    }
}
