package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;

/** Menu principal do Rixs Client (pode desligar no módulo "Menu principal"). */
public final class MainMenuScreen extends UiScreen {
    /** Ações que só o adaptador do jogo sabe fazer. */
    public interface Actions {
        void singleplayer();

        void multiplayer();

        void options();

        void quit();

        void vanillaMenu();
    }

    private final RixsCore core;
    private final Actions actions;
    private final String version;

    public MainMenuScreen(RixsCore core, Actions actions, String version) {
        this.core = core;
        this.actions = actions;
        this.version = version;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    @Override
    protected void layout() {
        float w = 160;
        float x = width / 2 - w / 2;
        float y = height / 2 - 6;
        widgets.add(
                new Button(() -> t("mainmenu.singleplayer"), true, actions::singleplayer)
                        .bounds(x, y, w, 20));
        widgets.add(
                new Button(() -> t("mainmenu.multiplayer"), false, actions::multiplayer)
                        .bounds(x, y + 24, w, 20));
        widgets.add(
                new Button(() -> t("mainmenu.mods"), false, core::openMenu)
                        .bounds(x, y + 48, w, 20));
        widgets.add(
                new Button(() -> t("mainmenu.options"), false, actions::options)
                        .bounds(x, y + 72, w / 2 - 2, 20));
        widgets.add(
                new Button(() -> t("mainmenu.quit"), false, actions::quit)
                        .bounds(x + w / 2 + 2, y + 72, w / 2 - 2, 20));
        widgets.add(
                new Button(() -> t("mainmenu.vanilla"), false, actions::vanillaMenu)
                        .bounds(width - 108, 6, 102, 14));
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        // Fundo: degradê escuro com um brilho vermelho em cima.
        r.fillRect(0, 0, width, height, Theme.BG | 0xFF000000);
        for (int i = 0; i < 40; i++) {
            r.fillRect(0, i * 2, width, 2, Theme.alpha(Theme.ACCENT, 28 - i * 28 / 40));
        }
        float logo = Math.min(64, height / 4);
        r.drawImage("logo", width / 2 - logo / 2, height / 2 - logo - 46, logo, logo);
        r.push();
        r.translate(width / 2, height / 2 - 40);
        r.scale(2);
        r.drawCenteredText("RIXS CLIENT", 0, 0, Theme.TEXT, true);
        r.pop();
        r.drawCenteredText(t("app.slogan"), width / 2, height / 2 - 20, Theme.MUTED, false);
        r.drawText(version, 4, height - 12, Theme.MUTED, false);
        String legal = t("mainmenu.notAffiliated");
        r.drawText(legal, width - r.textWidth(legal) - 4, height - 12, Theme.MUTED, false);
        super.render(r, mx, my);
    }

    @Override
    public void keyTyped(char c, int key) {
        // No menu principal, Esc não fecha nada.
    }
}
