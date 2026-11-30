package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;
import java.util.Locale;

/**
 * Menu principal na identidade da Rixs: logo oficial à esquerda, menu em lista com o corte do "R/"
 * no hover, panorama escurecido com um corte vermelho gigante atravessando a tela, conta no canto
 * de cima e novidades num painel chanfrado. Abre com uma varredura vermelha na primeira vez.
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
    private float accHover;
    private long lastFrame = Fx.now();

    public MainMenuScreen(RixsCore core, Actions actions) {
        this.core = core;
        this.actions = actions;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    private float pad() {
        return Math.max(16, width * 0.075f);
    }

    private float logoH() {
        return Math.max(26, Math.min(60, height * 0.15f));
    }

    private float rowH() {
        return Math.max(14, Math.min(18, height * 0.058f));
    }

    private float menuTop() {
        return height * 0.47f;
    }

    private float logoY() {
        return menuTop() - logoH() - 26;
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        intro = !introPlayed;
        introPlayed = true;
        long base = intro ? 900 : 0;
        float bw = Math.min(190, width * 0.42f);
        float bh = rowH();
        float gap = bh + 3;
        float bx = pad() - bh * Rx.SLANT - 2;
        float by = menuTop();
        String[] keys = {
            "mainmenu.singleplayer",
            "mainmenu.multiplayer",
            "mainmenu.modsShort",
            "mainmenu.cosmetics",
            "mainmenu.options",
            "mainmenu.quit"
        };
        Runnable[] acts = {
            actions::singleplayer,
            actions::multiplayer,
            core::openMenu,
            actions::cosmetics,
            actions::options,
            actions::quit
        };
        for (int i = 0; i < keys.length; i++) {
            final String key = keys[i];
            SlashButton b =
                    new SlashButton(
                                    String.format(Locale.ROOT, "%02d", i + 1),
                                    () -> t(key),
                                    acts[i])
                            .enter(opened, base + 120 + i * 60L);
            if (i == 0) {
                b.primary();
            }
            // Um respiro antes de "Sair".
            float extra = i == keys.length - 1 ? 5 : 0;
            widgets.add(b.bounds(bx, by + i * gap + extra, bw, bh));
        }
    }

    private void openAccounts() {
        host.open(new AccountScreen(core, core.offlineAccounts(), actions.accounts(), this));
    }

    // Caixa da conta (canto de cima, à direita).
    private float[] accountBox(Renderer2D r) {
        float w =
                Math.max(
                                r.smoothWidth(actions.accountName(), 8, true),
                                r.smoothWidth(actions.accountType(), 5.5f, true) + 4)
                        + 36;
        return new float[] {width - w - 12, 10, w, 24};
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - lastFrame;
        lastFrame = now;
        float in = intro ? Fx.easeOutCubic(Fx.progress(opened, 650, 700)) : 1;

        // Fundo: panorama, escurecido mais à esquerda (onde fica o menu).
        if (!actions.panorama(width, height, mx, my)) {
            r.fillRect(0, 0, width, height, Rx.BG);
        }
        r.fillGradientH(0, 0, width * 0.62f, height, 0xF00B0C10, 0x780B0C10);
        r.fillGradientH(width * 0.62f, 0, width * 0.38f + 1, height, 0x780B0C10, 0x580B0C10);
        r.fillGradient(0, height * 0.55f, width, height * 0.45f + 1, 0, 0xC00B0C10);
        // Corte gigante atravessando a tela (o "/" do logo), bem leve.
        float drift = (float) Math.sin(now / 4200.0) * 6;
        float bandX = width * 0.6f + drift;
        float k = (height + 20) * Rx.SLANT;
        Rx.slantedH(
                r,
                bandX,
                -10,
                width * 0.1f + k,
                height + 20,
                Fx.fade(0x1CFF2E4D, in),
                Fx.fade(0x04FF2E4D, in));
        Rx.slanted(r, bandX + width * 0.12f, -10, 1.5f + k, height + 20, Fx.fade(0x50FF2E4D, in));
        Rx.stripes(r, 0, 0, width, height, 9, 1, Fx.fade(0x03FFFFFF, in));
        Fx.embers(r, width, height, 0.45f);
        Fx.vignette(r, width, height, 0.7f);

        // Logo oficial, revelado por um corte que passa da esquerda para a direita.
        float px = pad();
        float lh = logoH();
        float lw = lh * 828f / 272f;
        float ly = logoY();
        float reveal = intro ? Fx.easeInOutCubic(Fx.progress(opened, 750, 650)) : 1;
        if (reveal > 0.001f) {
            r.drawGlow(px + lw * 0.15f, ly + lh * 0.55f, lh * 1.6f, Fx.fade(0x22FF2E4D, reveal));
            r.scissor(px - 4, ly - 4, (lw + 8) * reveal, lh + 8);
            r.drawImage("brand/wordmark", px, ly, lw, lh, 0xFFFFFFFF);
            r.endScissor();
            if (reveal < 0.999f) {
                Rx.slash(r, px - 4 + (lw + 8) * reveal, ly + lh / 2, lh * 1.5f, 3, Rx.RED);
            }
        }
        // Frase da marca.
        float tagT = intro ? Fx.easeOutCubic(Fx.progress(opened, 1250, 600)) : 1;
        String tag = t("mainmenu.tagline").toUpperCase(Locale.ROOT);
        float tagY = ly + lh + 8;
        Fx.drawSpaced(r, tag, px + (1 - tagT) * 10, tagY, Fx.fade(Rx.MUTED, tagT), 6f, 2.2f);
        float tagW = Fx.spacedWidth(r, tag, 6f, 2.2f);
        r.fillRect(px + tagW + 8, tagY + 3, 24 * tagT, 1, Fx.fade(Rx.RED, tagT));

        // Conta.
        float accT = intro ? Fx.easeOutCubic(Fx.progress(opened, 1300, 600)) : 1;
        float[] ab = accountBox(r);
        boolean accHov = mx >= ab[0] && mx < ab[0] + ab[2] && my >= ab[1] && my < ab[1] + ab[3];
        accHover = Fx.approach(accHover, accHov ? 1 : 0, dt, 14);
        float ax = ab[0] + (1 - accT) * 16;
        float ay = ab[1];
        Rx.chamfer(
                r,
                ax,
                ay,
                ab[2],
                ab[3],
                6,
                Rx.TL | Rx.BR,
                Fx.fade(Fx.mix(0xCC101116, 0xEE1A1B22, accHover), accT));
        Rx.chamferStroke(
                r,
                ax,
                ay,
                ab[2],
                ab[3],
                6,
                Rx.TL | Rx.BR,
                Fx.fade(Fx.mix(Rx.LINE, Rx.RED, accHover), accT));
        Rx.chamfer(r, ax + 4, ay + 4, 16, 16, 4, Rx.TL | Rx.BR, Fx.fade(Rx.RED_DEEP, accT));
        r.drawImage("ui/profile", ax + 7, ay + 7, 10, 10, Fx.fade(0xFFFFFFFF, accT));
        r.drawSmooth(actions.accountName(), ax + 25, ay + 4, Fx.fade(Rx.WHITE, accT), 8, true);
        r.drawSmooth(
                actions.accountType().toUpperCase(Locale.ROOT),
                ax + 25,
                ay + 14,
                Fx.fade(Fx.mix(Rx.MUTED, Rx.RED, accHover), accT),
                5.5f,
                true);

        // Novidades (direita, se couber).
        float newsT = intro ? Fx.easeOutCubic(Fx.progress(opened, 1450, 700)) : 1;
        float nw = Math.min(150, width * 0.3f);
        float nh = 60;
        float menuRight = pad() + Math.min(190, width * 0.42f);
        if (width - nw - 14 > menuRight + 16 && newsT > 0.01f) {
            float nx = width - nw - 14 + (1 - newsT) * 24;
            float ny = height - nh - 28;
            Rx.panel(r, nx, ny, nw, nh, newsT);
            Rx.label(r, t("mainmenu.news"), nx + 10, ny + 8, 5.5f, Fx.fade(Rx.RED, newsT));
            r.drawSmooth(
                    t("mainmenu.newsTitle"), nx + 10, ny + 17, Fx.fade(Rx.WHITE, newsT), 11, true);
            float ly2 = ny + 33;
            for (String line : Rx.wrap(r, t("mainmenu.newsBody2"), nw - 20, 6, false)) {
                r.drawSmooth(line, nx + 10, ly2, Fx.fade(0xFFB4B5BE, newsT), 6, false);
                ly2 += 8;
            }
        }

        // Rodapé: linha fina e os textos dos cantos.
        float footT = intro ? Fx.easeOutCubic(Fx.progress(opened, 1100, 600)) : 1;
        float fy = height - 18;
        r.fillGradientH(0, fy, width * 0.5f, 1, 0, Fx.fade(0x22FFFFFF, footT));
        r.fillGradientH(width * 0.5f, fy, width * 0.5f, 1, Fx.fade(0x22FFFFFF, footT), 0);
        r.drawSmooth(
                actions.versionLine(), px, height - 12, Fx.fade(0x99FFFFFF, footT), 6.5f, false);
        String legal = t("mainmenu.notAffiliated");
        r.drawSmooth(
                legal,
                width - r.smoothWidth(legal, 6.5f, false) - 14,
                height - 12,
                Fx.fade(0x70FFFFFF, footT),
                6.5f,
                false);

        super.render(r, mx, my);
        Fx.renderToast(r, width);

        // Abertura: o "R/" aparece no preto e uma faixa vermelha inclinada varre a tela.
        if (intro) {
            float sweep = Fx.easeInOutCubic(Fx.progress(opened, 450, 800));
            if (sweep < 1) {
                float kk = height * Rx.SLANT;
                float edge = -kk + (width + 2 * kk) * sweep;
                r.fillPoly(
                        new float[] {edge + kk, 0, width + kk, 0, width + kk, height, edge, height},
                        0xFF07070A);
                Rx.slantedH(r, edge - 40, 0, 40 + kk, height, 0x00FF2E4D, 0xFFFF2E4D);
                Rx.slanted(r, edge - 1, 0, 3 + kk, height, 0xFFFFFFFF);
                float pre = Fx.easeOutCubic(Fx.progress(opened, 0, 350));
                float s = Math.min(48, height * 0.2f);
                float sw = s * 233f / 256f;
                float sx = width / 2 - sw / 2;
                // O símbolo só aparece do lado ainda preto.
                r.scissor(Math.max(0, edge + kk * 0.5f), 0, width, height);
                r.drawImage(
                        "brand/symbol",
                        sx,
                        height / 2 - s / 2 + (1 - pre) * 6,
                        sw,
                        s,
                        Fx.fade(0xFFFFFFFF, pre));
                r.endScissor();
            }
        }
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        if (button == 0 && accHover > 0.5f) {
            openAccounts();
            return;
        }
        super.mouseClicked(mx, my, button);
    }

    @Override
    public void keyTyped(char c, int key) {
        // No menu principal, Esc não fecha nada.
    }
}
