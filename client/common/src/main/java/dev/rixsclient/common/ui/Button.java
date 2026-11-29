package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.function.Supplier;

public final class Button extends Widget {
    private final Supplier<String> label;
    private final Runnable action;
    private final boolean primary;

    public Button(Supplier<String> label, boolean primary, Runnable action) {
        this.label = label;
        this.primary = primary;
        this.action = action;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        boolean hover = hovered(mx, my);
        int bg =
                primary
                        ? (hover ? Theme.ACCENT : Theme.ACCENT_STRONG)
                        : (hover ? Theme.SURFACE3 : Theme.SURFACE2);
        r.fillRoundedRect(x, y, w, h, 4, bg);
        r.drawCenteredText(
                label.get(), x + w / 2, y + (h - r.fontHeight()) / 2 + 1, Theme.TEXT, false);
    }

    @Override
    public boolean mouseClicked(float mx, float my, int button) {
        if (button == 0 && hovered(mx, my)) {
            action.run();
            return true;
        }
        return false;
    }
}
