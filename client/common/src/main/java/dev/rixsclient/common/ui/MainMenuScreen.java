package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;

/**
 * Menu principal: panorama desfocado, logo grande no centro, dois botões largos de vidro com letras
 * espaçadas, uma fileira de atalhos quadrados embaixo, conta no canto de cima, card de novidades e
 * versão nos cantos. Abre com um fade de cinema na primeira vez.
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

        /** Linha de versão do canto (ex.: "Rixs Client 0.3.0 (1.8.9)"). */
        String versionLine();

        /** Trocar de conta offline. */
        AccountScreen.Actions accounts();

        /** Abrir os cosméticos. */
        void cosmetics();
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

    private float logoSize() {
        return Math.min(96, height * 0.27f);
    }

    private float buttonsTop() {
        return height * 0.52f;
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        intro = !introPlayed;
        introPlayed = true;
        long base = intro ? 700 : 0;
        float bw = Math.min(260, width * 0.46f);
        float bx = width / 2 - bw / 2;
        float by = buttonsTop();
        widgets.add(
                new GlassButton(() -> t("mainmenu.singleplayer"), actions::singleplayer)
                        .enter(opened, base)
                        .bounds(bx, by, bw, 22));
        widgets.add(
                new GlassButton(() -> t("mainmenu.multiplayer"), actions::multiplayer)
                        .enter(opened, base + 90)
                        .bounds(bx, by + 28, bw, 22));
        // Fileira de atalhos.
        String[][] row = {
            {"profile", "mainmenu.accounts"},
            {"armorhud", "mainmenu.cosmetics"},
            {"gear", "mainmenu.options"},
            {"all", "mainmenu.mods"},
            {"globe", "mainmenu.servers"},
            {"power", "mainmenu.quit"}
        };
        Runnable[] acts = {
            this::openAccounts,
            actions::cosmetics,
            actions::options,
            core::openMenu,
            actions::multiplayer,
            actions::quit
        };
        float is = 22;
        float gap = 7;
        float rowW = row.length * is + (row.length - 1) * gap;
        float ix = width / 2 - rowW / 2;
        float iy = height - 34;
        for (int i = 0; i < row.length; i++) {
            final String key = row[i][1];
            widgets.add(
                    new IconButton(row[i][0], () -> t(key), acts[i])
                            .enter(opened, base + 200 + i * 50L)
                            .bounds(ix + i * (is + gap), iy, is, is));
        }
        // Canto de cima: conta.
        widgets.add(
                new IconButton("profile", () -> actions.accountName(), this::openAccounts)
                        .enter(opened, base + 500)
                        .bounds(10, 10, 20, 20));
    }

    private void openAccounts() {
        host.open(new AccountScreen(core, core.offlineAccounts(), actions.accounts(), this));
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        // Fundo: panorama desfocado + tom do Rixs + brasas.
        if (!actions.panorama(width, height, mx, my)) {
            Fx.background(r, width, height, 1f);
        } else {
            r.fillGradient(0, 0, width, height, 0x3C050508, 0xB00A0408);
            r.drawGlow(width / 2, height * 0.32f, height * 0.6f, 0x22FF2D55);
            Fx.embers(r, width, height, 0.5f);
            Fx.vignette(r, width, height, 0.75f);
        }

        // Logo grande.
        float logoT = intro ? Fx.easeOutCubic(Fx.progress(opened, 200, 1000)) : 1;
        float logo = logoSize();
        float cx = width / 2;
        float ly = buttonsTop() - logo - 38;
        float pulse = 0.75f + 0.25f * (float) Math.sin(Fx.now() / 1100.0);
        r.drawGlow(cx, ly + logo / 2, logo * 1.4f, Fx.fade(0x40FF2D55, logoT * pulse));
        r.push();
        r.translate(cx, ly + logo / 2);
        r.scale(1.1f - 0.1f * logoT);
        r.drawImage("logo", -logo / 2, -logo / 2, logo, logo, Fx.fade(0xFFFFFFFF, logoT));
        r.pop();
        // Nome.
        float wordT = intro ? Fx.easeOutCubic(Fx.progress(opened, 500, 800)) : 1;
        float ts = Math.min(20, height * 0.06f);
        float tw = Fx.spacedWidth(r, "RIXS CLIENT", ts, ts * 0.12f);
        Fx.drawSpaced(
                r,
                "RIXS CLIENT",
                cx - tw / 2,
                ly + logo + 8,
                Fx.fade(0xFFFFFFFF, wordT),
                ts,
                ts * 0.12f);

        // Card de novidades (canto de baixo, à direita).
        float newsT = intro ? Fx.easeOutCubic(Fx.progress(opened, 1100, 700)) : 1;
        float nw = 150;
        float nh = 46;
        float buttonsRight = width / 2 + Math.min(260, width * 0.46f) / 2;
        if (width - nw - 10 > buttonsRight + 8 && newsT > 0.01f) {
            float nx = width - nw - 10 + (1 - newsT) * 20;
            float ny = height - nh - 48;
            r.drawNineSlice("ui/sprites/card", nx, ny, nw, nh, 24, 6, Fx.fade(0xFFFFFFFF, newsT));
            r.fillGradientH(nx + 2, ny + 2, nw * 0.6f, nh - 4, Fx.fade(0x33FF2D55, newsT), 0);
            Fx.drawSpaced(
                    r, t("mainmenu.news"), nx + 9, ny + 7, Fx.fade(Theme.ACCENT, newsT), 6, 1.2f);
            r.drawSmooth("RIXS 0.3", nx + 9, ny + 16, Fx.fade(0xFFFFFFFF, newsT), 11, true);
            r.drawSmooth(
                    fit(r, t("mainmenu.newsBody"), nw - 18, 6),
                    nx + 9,
                    ny + 32,
                    Fx.fade(0xFFBFBFC8, newsT),
                    6,
                    false);
        }

        // Cantos de baixo.
        float footT = intro ? Fx.easeOutCubic(Fx.progress(opened, 900, 600)) : 1;
        r.drawSmooth(
                actions.versionLine(), 10, height - 16, Fx.fade(0xB0FFFFFF, footT), 7.5f, false);
        String legal = t("mainmenu.notAffiliated");
        r.drawSmooth(
                legal,
                width - r.smoothWidth(legal, 7.5f, false) - 10,
                height - 16,
                Fx.fade(0x90FFFFFF, footT),
                7.5f,
                false);
        // Conta (ao lado do botão do canto de cima).
        r.drawSmooth(actions.accountName(), 36, 11, Fx.fade(0xFFFFFFFF, footT), 8, true);
        r.drawSmooth(actions.accountType(), 36, 21, Fx.fade(0xFF8A8A95, footT), 6, false);

        super.render(r, mx, my);
        Fx.renderToast(r, width);

        // Abertura: sai do preto.
        if (intro) {
            float fade = 1 - Fx.easeInOutCubic(Fx.progress(opened, 0, 900));
            if (fade > 0.001f) {
                r.fillRect(0, 0, width, height, Fx.fade(0xFF000000, fade));
            }
        }
    }

    private static String fit(Renderer2D r, String s, float max, float size) {
        if (r.smoothWidth(s, size, false) <= max) {
            return s;
        }
        String out = s;
        while (out.length() > 1 && r.smoothWidth(out + "…", size, false) > max) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "…";
    }

    @Override
    public void keyTyped(char c, int key) {
        // No menu principal, Esc não fecha nada.
    }
}
