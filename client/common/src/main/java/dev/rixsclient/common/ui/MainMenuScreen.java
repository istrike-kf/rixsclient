package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;

/**
 * Menu principal do Rixs Client: panorama do mundo desfocado ao fundo com o tom do Rixs, logo no
 * centro, dois botões largos e uma fileira de ícones; conta e versão nos cantos. Abre com um fade
 * de cinema na primeira vez.
 */
public final class MainMenuScreen extends UiScreen {
    /** O que só o adaptador do jogo sabe fazer. */
    public interface Actions {
        void singleplayer();

        void multiplayer();

        void options();

        void quit();

        /** Desenha o panorama do mundo; devolve false se não conseguir. */
        boolean panorama(float width, float height, float mouseX, float mouseY);

        String accountName();

        /** "Microsoft" ou "Offline". */
        String accountType();

        /** Linha de versão do canto (ex.: "Rixs Client 0.3.0 · OptiFine HD_U_M5"). */
        String versionLine();
    }

    private static boolean introPlayed;
    private final RixsCore core;
    private final Actions actions;
    private long opened;
    private boolean intro;

    public MainMenuScreen(RixsCore core, Actions actions) {
        this.core = core;
        this.actions = actions;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    private static final float BW = 200;

    @Override
    protected void layout() {
        opened = Fx.now();
        intro = !introPlayed;
        introPlayed = true;
        long base = intro ? 700 : 0;
        float x = width / 2 - BW / 2;
        float y = height * 0.52f;
        widgets.add(
                new Button(
                                () -> t("mainmenu.singleplayer").toUpperCase(),
                                false,
                                actions::singleplayer)
                        .enter(opened, base)
                        .bounds(x, y, BW, 22));
        widgets.add(
                new Button(
                                () -> t("mainmenu.multiplayer").toUpperCase(),
                                false,
                                actions::multiplayer)
                        .enter(opened, base + 80)
                        .bounds(x, y + 26, BW, 22));
        float is = 22;
        float gap = 6;
        float rowW = is * 3 + gap * 2;
        float ix = width / 2 - rowW / 2;
        float iy = y + 56;
        widgets.add(
                new IconButton("gear", () -> t("mainmenu.options"), actions::options)
                        .enter(opened, base + 180)
                        .bounds(ix, iy, is, is));
        widgets.add(
                new IconButton("mods", () -> t("mainmenu.mods"), core::openMenu)
                        .enter(opened, base + 230)
                        .bounds(ix + is + gap, iy, is, is));
        widgets.add(
                new IconButton("power", () -> t("mainmenu.quit"), actions::quit)
                        .enter(opened, base + 280)
                        .bounds(ix + (is + gap) * 2, iy, is, is));
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        // Fundo: panorama + tom do Rixs + brasas.
        if (!actions.panorama(width, height, mx, my)) {
            Fx.background(r, width, height, 1f);
        } else {
            r.fillGradient(0, 0, width, height, 0x55050508, 0xC00A0408);
            r.drawGlow(width / 2, height * 1.1f, height, 0x55FF2D55);
            Fx.embers(r, width, height, 0.6f);
            Fx.vignette(r, width, height, 0.7f);
        }

        // Logo.
        float logoT = intro ? Fx.easeOutCubic(Fx.progress(opened, 250, 900)) : 1;
        float logo = Math.min(64, height / 4.5f);
        float cx = width / 2;
        float ly = height * 0.52f - logo - 44;
        float pulse = 0.75f + 0.25f * (float) Math.sin(Fx.now() / 1000.0);
        r.drawGlow(cx, ly + logo / 2, logo * 1.7f, Fx.fade(0x55FF2D55, logoT * pulse));
        r.push();
        r.translate(cx, ly + logo / 2);
        r.scale(1.12f - 0.12f * logoT);
        r.drawImage("logo", -logo / 2, -logo / 2, logo, logo, Fx.fade(0xFFFFFFFF, logoT));
        r.pop();
        float wordT = intro ? Fx.easeOutCubic(Fx.progress(opened, 550, 700)) : 1;
        String word = "R I X S   C L I E N T";
        r.drawCenteredText(word, cx, ly + logo + 10, Fx.fade(0xFFFFFFFF, wordT), true);
        r.fillGradientH(
                cx - 60 * wordT, ly + logo + 22, 60 * wordT, 1, 0, Fx.fade(Theme.ACCENT, wordT));
        r.fillGradientH(cx, ly + logo + 22, 60 * wordT, 1, Fx.fade(Theme.ACCENT, wordT), 0);

        // Cantos: conta e versão.
        float footT = intro ? Fx.easeOutCubic(Fx.progress(opened, 1000, 600)) : 1;
        float by = height - 26;
        r.fillRoundedRect(8, by, 20, 20, 3, Fx.fade(0xB0121216, footT));
        r.drawImage("icons/user", 12, by + 4, 12, 12, Fx.fade(0xFFFF2D55, footT));
        r.drawText(actions.accountName(), 33, by + 2, Fx.fade(0xFFFFFFFF, footT), true);
        r.drawText(actions.accountType(), 33, by + 12, Fx.fade(0xFF8A8A95, footT), false);
        String v = actions.versionLine();
        r.drawText(v, width - r.textWidth(v) - 8, by + 2, Fx.fade(0xFFDADAE0, footT), true);
        String legal = t("mainmenu.notAffiliated");
        r.drawText(
                legal, width - r.textWidth(legal) - 8, by + 12, Fx.fade(0xFF6E6E78, footT), false);

        super.render(r, mx, my);

        // Abertura: sai do preto.
        if (intro) {
            float fade = 1 - Fx.easeInOutCubic(Fx.progress(opened, 0, 900));
            if (fade > 0.001f) {
                r.fillRect(0, 0, width, height, Fx.fade(0xFF000000, fade));
            }
        }
    }

    @Override
    public void keyTyped(char c, int key) {
        // No menu principal, Esc não fecha nada.
    }
}
