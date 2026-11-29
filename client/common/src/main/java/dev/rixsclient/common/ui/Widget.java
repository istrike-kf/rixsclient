package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;

/** Peça básica da RixsUI. Coordenadas absolutas em pixels da GUI. */
public abstract class Widget {
    public float x;
    public float y;
    public float w;
    public float h;

    public Widget bounds(float x, float y, float w, float h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        return this;
    }

    public boolean hovered(float mx, float my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public abstract void render(Renderer2D r, float mx, float my);

    /** Devolve true se usou o clique. */
    public boolean mouseClicked(float mx, float my, int button) {
        return false;
    }

    public void mouseReleased(float mx, float my, int button) {}

    public void mouseDragged(float mx, float my, int button) {}

    /** Devolve true se usou a tecla. */
    public boolean keyTyped(char c, int key) {
        return false;
    }
}
