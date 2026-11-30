package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;

/**
 * Tela de pausa do Rixs Client: o mundo continua visível atrás, escurecido; painel lateral com
 * entrada animada e informações da sessão.
 */
public final class PauseScreen extends UiScreen {
    /** Ações que só o adaptador do jogo sabe fazer. */
    public interface Actions {
        void resume();

        void options();

        void stats();

        void achievements();

        /** Abrir para LAN (só singleplayer). */
        void lan();

        boolean canLan();

        /** Mundo local (singleplayer)? */
        boolean singleplayer();

        void disconnect();

        /** "Servidor: ..." ou "Mundo: ...". */
        String place();

        void cosmetics();
    }

    private final RixsCore core;
    private final Actions actions;
    private long opened;

    public PauseScreen(RixsCore core, Actions actions) {
        this.core = core;
        this.actions = actions;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    private float panelW() {
        return Math.min(200, width * 0.42f);
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        float pw = panelW();
        float x = 18;
        float w = pw - 36;
        // Centraliza os botões entre o cabeçalho (50) e o rodapé (36).
        float total = actions.canLan() ? 151 : 127;
        float y = Math.max(50, 50 + ((height - 86) - total) / 2);
        widgets.add(
                new Button(() -> t("pause.resume"), true, actions::resume)
                        .enter(opened, 60)
                        .bounds(x, y, w, 22));
        widgets.add(
                new Button(() -> t("mainmenu.mods"), false, core::openMenu)
                        .enter(opened, 110)
                        .bounds(x, y + 27, w, 20));
        widgets.add(
                new Button(() -> t("mainmenu.options"), false, actions::options)
                        .enter(opened, 160)
                        .bounds(x, y + 51, w / 2 - 2, 20));
        widgets.add(
                new Button(() -> t("mainmenu.cosmetics"), false, actions::cosmetics)
                        .enter(opened, 180)
                        .bounds(x + w / 2 + 2, y + 51, w / 2 - 2, 20));
        widgets.add(
                new Button(() -> t("pause.achievements"), false, actions::achievements)
                        .enter(opened, 210)
                        .bounds(x, y + 75, w / 2 - 2, 20));
        widgets.add(
                new Button(() -> t("pause.stats"), false, actions::stats)
                        .enter(opened, 240)
                        .bounds(x + w / 2 + 2, y + 75, w / 2 - 2, 20));
        if (actions.canLan()) {
            widgets.add(
                    new Button(() -> t("pause.lan"), false, actions::lan)
                            .enter(opened, 270)
                            .bounds(x, y + 99, w, 20));
        }
        widgets.add(
                new Button(
                                () ->
                                        t(
                                                actions.singleplayer()
                                                        ? "pause.disconnect"
                                                        : "pause.disconnectServer"),
                                false,
                                actions::disconnect)
                        .enter(opened, 320)
                        .bounds(x, y + (actions.canLan() ? 129 : 105), w, 20));
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 380));
        // Escurece o mundo e desliza o painel da esquerda.
        r.fillRect(0, 0, width, height, Fx.fade(0x88050507, p));
        Fx.vignette(r, width, height, 0.6f * p);
        float pw = panelW();
        r.push();
        r.translate(-(1 - p) * pw, 0);
        r.fillGradientH(0, 0, pw, height, 0xFC0A0A0E, 0xF4101016);
        r.fillGradient(
                pw - 1, 0, 1, height, Fx.fade(Theme.ACCENT, 0.1f), Fx.fade(0xFFFF8A3D, 0.7f));
        r.drawGlow(0, height / 2f, pw, 0x22FF2D55);
        r.drawImage("logo", 18, 18, 20, 20);
        float rw = r.drawSmooth("RIXS ", 44, 18, 0xFFFFFFFF, 10, true);
        r.drawSmooth("CLIENT", 44 + rw, 18, Theme.ACCENT, 10, true);
        r.drawSmooth(t("pause.title"), 44, 30, Theme.MUTED, 7, false);
        r.drawImage("ui/sprites/glow_line", 18, 44, pw - 36, 2);
        r.drawSmooth(actions.place(), 18, height - 30, Theme.MUTED, 7, false);
        String fps = core.game().fps() + " FPS";
        r.drawSmooth(fps, 18, height - 19, 0xFFDADAE0, 7, true);
        r.pop();
        super.render(r, mx, my);
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == KEY_ESCAPE) {
            actions.resume();
            return;
        }
        super.keyTyped(c, key);
    }
}
