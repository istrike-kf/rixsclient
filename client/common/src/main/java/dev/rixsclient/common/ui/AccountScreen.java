package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.OfflineAccounts;
import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;
import java.util.List;

/** Trocar de conta offline sem fechar o jogo (estilo Pixel Client). */
public final class AccountScreen extends UiScreen {
    /** O que só o adaptador do jogo sabe fazer. */
    public interface Actions {
        String current();

        /** Troca a sessão para uma conta offline com esse nick. */
        void switchTo(String nick);
    }

    private final RixsCore core;
    private final OfflineAccounts accounts;
    private final Actions actions;
    private final UiScreen parent;
    private TextField nick;
    private long opened;
    private String error;

    public AccountScreen(
            RixsCore core, OfflineAccounts accounts, Actions actions, UiScreen parent) {
        this.core = core;
        this.accounts = accounts;
        this.actions = actions;
        this.parent = parent;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    private float px() {
        return width / 2 - 110;
    }

    private float py() {
        return Math.max(20, height / 2 - 105);
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        nick = new TextField(t("gameaccounts.nickPlaceholder"), 16, s -> error = null);
        nick.bounds(px() + 12, py() + 36, 140, 18);
        nick.focus(true);
        widgets.add(nick);
        widgets.add(
                new Button(() -> t("gameaccounts.add"), true, this::addCurrent)
                        .bounds(px() + 158, py() + 36, 50, 18));
        widgets.add(
                new Button(() -> t("menu.back"), false, () -> host.open(parent))
                        .bounds(px() + 12, py() + 186, 196, 18));
    }

    private void addCurrent() {
        String n = nick.text().trim();
        if (!accounts.add(n)) {
            error = t("gameaccounts.invalid");
            return;
        }
        use(n);
    }

    private void use(String n) {
        accounts.add(n);
        actions.switchTo(n);
        Fx.toast(core.lang().t("gameaccounts.switched", "name", n));
        host.open(parent);
    }

    private float rowY(int i) {
        return py() + 64 + i * 20;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 300));
        // A tela de trás continua aparecendo, escurecida.
        parent.render(r, -1, -1);
        r.fillRect(0, 0, width, height, Fx.fade(0xAA000000, p));
        float x = px();
        float y = py();
        Rx.panel(r, x, y, 220, 214, p);
        Fx.drawSpaced(
                r,
                t("gameaccounts.title").toUpperCase(java.util.Locale.ROOT),
                x + 14,
                y + 10,
                Rx.WHITE,
                10,
                1.8f);
        r.drawSmooth(
                core.lang().t("gameaccounts.current", "name", actions.current()),
                x + 12,
                y + 24,
                0xFF8A8A95,
                6.5f,
                false);
        List<String> list = accounts.all();
        int shown = Math.min(list.size(), 6);
        for (int i = 0; i < shown; i++) {
            String n = list.get(i);
            float ry = rowY(i);
            boolean hov = mx >= x + 12 && mx < x + 208 && my >= ry && my < ry + 18;
            boolean cur = n.equals(actions.current());
            Rx.chamfer(
                    r,
                    x + 12,
                    ry,
                    196,
                    18,
                    5,
                    Rx.TL | Rx.BR,
                    cur ? 0xFF1D1015 : hov ? Rx.CELL_HOVER : Rx.CELL);
            Rx.chamferStroke(
                    r,
                    x + 12,
                    ry,
                    196,
                    18,
                    5,
                    Rx.TL | Rx.BR,
                    cur ? 0xFF8A1A2E : hov ? 0xFF3A3B44 : 0xFF202128);
            if (cur) {
                Rx.slanted(r, x + 13, ry + 3, 2, 12, Rx.RED);
            }
            r.drawImage("ui/profile", x + 17, ry + 4, 10, 10, cur ? Rx.RED : 0xFFBFBFC8);
            r.drawSmooth(n, x + 32, ry + 5, 0xFFFFFFFF, 7.5f, cur);
            if (cur) {
                r.drawSmooth(t("gameaccounts.inUse"), x + 150, ry + 5.5f, Rx.RED, 6, true);
            } else {
                r.drawImage("ui/trash", x + 194, ry + 5, 8, 8, hov ? 0xFFFF6B6E : 0xFF6E6E78);
            }
        }
        if (list.isEmpty()) {
            r.drawSmoothCentered(t("gameaccounts.empty"), x + 110, y + 100, 0xFF8A8A95, 7, false);
        }
        if (error != null) {
            r.drawSmooth(error, x + 12, y + 56, Theme.ERROR, 6.5f, false);
        }
        super.render(r, mx, my);
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        List<String> list = accounts.all();
        float x = px();
        for (int i = 0; i < Math.min(list.size(), 6); i++) {
            float ry = rowY(i);
            if (mx >= x + 12 && mx < x + 208 && my >= ry && my < ry + 18) {
                String n = list.get(i);
                if (mx >= x + 190 && !n.equals(actions.current())) {
                    accounts.remove(n);
                } else {
                    use(n);
                }
                return;
            }
        }
        super.mouseClicked(mx, my, button);
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == 28 && nick.focused()) { // Enter
            addCurrent();
            return;
        }
        if (key == KEY_ESCAPE) {
            host.open(parent);
            return;
        }
        super.keyTyped(c, key);
    }
}
