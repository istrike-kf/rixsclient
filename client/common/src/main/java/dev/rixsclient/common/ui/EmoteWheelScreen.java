package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.modules.EmoteModule;
import dev.rixsclient.render.Renderer2D;

/** Roda de emotes: aponte com o mouse e clique (ou solte a tecla) para escolher. */
public final class EmoteWheelScreen extends UiScreen {
    private final RixsCore core;
    private final EmoteModule emotes;
    private long opened;
    private int hovered = -1;

    public EmoteWheelScreen(RixsCore core, EmoteModule emotes) {
        this.core = core;
        this.emotes = emotes;
    }

    @Override
    protected void layout() {
        opened = Fx.now();
    }

    private float radius() {
        return Math.min(width, height) * 0.3f;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        float p = Fx.easeOutBack(Fx.progress(opened, 0, 300));
        float cx = width / 2;
        float cy = height / 2;
        float rad = radius() * (0.6f + 0.4f * p);
        r.fillRect(0, 0, width, height, Fx.fade(0x66000000, Math.min(1, p)));
        r.drawGlow(cx, cy, rad * 1.5f, Fx.fade(0x33FF2D55, Math.min(1, p)));
        int n = EmoteModule.EMOTES.length;
        double ang = Math.atan2(my - cy, mx - cx);
        double dist = Math.hypot(mx - cx, my - cy);
        hovered = -1;
        if (dist > rad * 0.3f) {
            double a = (ang + Math.PI / 2 + Math.PI * 2 + Math.PI / n) % (Math.PI * 2);
            hovered = (int) (a / (Math.PI * 2 / n));
        }
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + i * Math.PI * 2 / n;
            float ix = cx + (float) Math.cos(a) * rad;
            float iy = cy + (float) Math.sin(a) * rad;
            boolean hov = i == hovered;
            float size = hov ? 34 : 30;
            r.drawImage(
                    hov ? "ui/sprites/tab_on" : "ui/sprites/tab",
                    ix - size / 2,
                    iy - size / 2,
                    size,
                    size);
            r.drawImage("cos/emote", ix - 8, iy - 11, 16, 16, 0xFFFFFFFF);
            String label = core.lang().t("emote." + EmoteModule.EMOTES[i]);
            r.drawSmoothCentered(
                    label, ix, iy + size / 2 + 3, hov ? 0xFFFFFFFF : 0xFFBFBFC8, 7, hov);
        }
        // Centro.
        r.drawImage("ui/sprites/tab", cx - 22, cy - 22, 44, 44);
        String title =
                hovered >= 0
                        ? core.lang().t("emote." + EmoteModule.EMOTES[hovered])
                        : core.lang().t("emote.title");
        r.drawSmoothCentered(title, cx, cy - 4, 0xFFFFFFFF, 7.5f, true);
        super.render(r, mx, my);
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        if (hovered >= 0) {
            emotes.play(EmoteModule.EMOTES[hovered]);
        }
        host.close();
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == KEY_ESCAPE) {
            host.close();
        }
    }
}
