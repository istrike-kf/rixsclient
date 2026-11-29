package dev.rixsclient.common.ui;

import dev.rixsclient.render.Renderer2D;
import java.util.ArrayList;
import java.util.List;

/** Tela da RixsUI. O adaptador da versão hospeda a tela dentro de uma tela do Minecraft. */
public abstract class UiScreen {
    /** Quem hospeda a tela (adaptador do jogo). */
    public interface Host {
        void close();

        void open(UiScreen screen);
    }

    public static final int KEY_ESCAPE = 1;
    protected final List<Widget> widgets = new ArrayList<>();
    protected Host host;
    protected float width;
    protected float height;

    public final void attach(Host host, float width, float height) {
        this.host = host;
        this.width = width;
        this.height = height;
        widgets.clear();
        layout();
    }

    /** Monta os widgets para o tamanho atual. */
    protected abstract void layout();

    public void render(Renderer2D r, float mx, float my) {
        for (Widget w : widgets) {
            w.render(r, mx, my);
        }
    }

    public void mouseClicked(float mx, float my, int button) {
        for (Widget w : new ArrayList<>(widgets)) {
            if (w.mouseClicked(mx, my, button)) {
                return;
            }
        }
    }

    public void mouseReleased(float mx, float my, int button) {
        for (Widget w : widgets) {
            w.mouseReleased(mx, my, button);
        }
    }

    public void mouseDragged(float mx, float my, int button) {
        for (Widget w : widgets) {
            w.mouseDragged(mx, my, button);
        }
    }

    public void scrolled(float mx, float my, int amount) {}

    public void keyTyped(char c, int key) {
        for (Widget w : widgets) {
            if (w.keyTyped(c, key)) {
                return;
            }
        }
        if (key == KEY_ESCAPE) {
            host.close();
        }
    }

    /** Chamado ao fechar (salvar configurações, por exemplo). */
    public void onClose() {}
}
