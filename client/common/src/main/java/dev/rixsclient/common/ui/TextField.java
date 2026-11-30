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
        r.drawNineSlice(
                focused ? "ui/sprites/textbox_focus" : "ui/sprites/textbox",
                x,
                y,
                w,
                h,
                18,
                6,
                0xFFFFFFFF);
        float size = Math.min(7.5f, h * 0.45f);
        float ty = y + (h - size) / 2f - 0.5f;
        float tx = x + 7;
        if (text.isEmpty() && !focused) {
            r.drawImage("ui/search", tx, y + (h - 8) / 2f, 8, 8, Theme.MUTED);
            r.drawSmooth(placeholder, tx + 11, ty, Theme.MUTED, size, false);
        } else {
            String shown = text;
            while (r.smoothWidth(shown, size, false) > w - 16 && shown.length() > 0) {
                shown = shown.substring(1);
            }
            float end = r.drawSmooth(shown, tx, ty, Theme.TEXT, size, false);
            if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
                r.fillRect(tx + end + 0.5f, ty, 0.75f, size + 1, Theme.TEXT);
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
