package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.function.Consumer;

/** Campo de texto de uma linha (busca, códigos de perfil). */
public final class TextField extends Widget {
    public static final int KEY_BACK = 14;
    public static final int KEY_ESCAPE = 1;
    private final String placeholder;
    private final int maxLength;
    private final Consumer<String> onChange;
    private String text = "";
    private boolean focused;

    public TextField(String placeholder, int maxLength, Consumer<String> onChange) {
        this.placeholder = placeholder;
        this.maxLength = maxLength;
        this.onChange = onChange;
    }

    public String text() {
        return text;
    }

    public void setText(String t) {
        text = t.length() > maxLength ? t.substring(0, maxLength) : t;
        onChange.accept(text);
    }

    public void focus(boolean f) {
        focused = f;
    }

    public boolean focused() {
        return focused;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        r.fillRoundedRect(x, y, w, h, 4, Theme.SURFACE2);
        if (focused) {
            r.outlineRect(x, y, w, h, Theme.ACCENT);
        }
        float ty = y + (h - r.fontHeight()) / 2 + 1;
        if (text.isEmpty() && !focused) {
            r.drawText(placeholder, x + 6, ty, Theme.MUTED, false);
        } else {
            String shown = text;
            while (r.textWidth(shown) > w - 14 && shown.length() > 0) {
                shown = shown.substring(1);
            }
            float end = r.drawText(shown, x + 6, ty, Theme.TEXT, false);
            if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
                r.fillRect(x + 6 + end, ty - 1, 1, r.fontHeight(), Theme.TEXT);
            }
        }
    }

    @Override
    public boolean mouseClicked(float mx, float my, int button) {
        focused = hovered(mx, my);
        return focused;
    }

    @Override
    public boolean keyTyped(char c, int key) {
        if (!focused) {
            return false;
        }
        if (key == KEY_BACK) {
            if (!text.isEmpty()) {
                setText(text.substring(0, text.length() - 1));
            }
            return true;
        }
        if (key == KEY_ESCAPE) {
            focused = false;
            return false;
        }
        if (c >= ' ' && c != 127) {
            setText(text + c);
            return true;
        }
        return false;
    }
}
