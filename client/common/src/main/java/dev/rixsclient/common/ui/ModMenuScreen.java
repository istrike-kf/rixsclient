package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.i18n.Lang;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.render.Renderer2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Menu de mods (Right Shift): grade de cards com busca. Clique no card liga/desliga; clique com o
 * botão direito (ou na engrenagem) abre as configurações do módulo.
 */
public final class ModMenuScreen extends UiScreen {
    private final RixsCore core;
    private TextField search;
    private final List<Module> shown = new ArrayList<>();
    private float scroll;
    private float panelX;
    private float panelY;
    private float panelW;
    private float panelH;
    private static final float CARD_W = 96;
    private static final float CARD_H = 52;
    private static final float GAP = 6;

    public ModMenuScreen(RixsCore core) {
        this.core = core;
    }

    private Lang lang() {
        return core.lang();
    }

    /** Palavras extras para a busca ("teclas" encontra Keystrokes). */
    private boolean matches(Module m, String q) {
        if (q.isEmpty()) {
            return true;
        }
        String haystack =
                (lang().t(m.nameKey())
                                + " "
                                + lang().t(m.descriptionKey())
                                + " "
                                + m.id()
                                + " "
                                + lang().t("module." + m.id() + ".keywords"))
                        .toLowerCase(Locale.ROOT);
        for (String word : q.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!haystack.contains(word)) {
                return false;
            }
        }
        return true;
    }

    private void filter(String q) {
        shown.clear();
        for (Module m : core.modules().all()) {
            if (matches(m, q.trim())) {
                shown.add(m);
            }
        }
        scroll = 0;
    }

    @Override
    protected void layout() {
        panelW = Math.min(width - 20, CARD_W * 4 + GAP * 5 + 4);
        panelH = Math.min(height - 20, 260);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        search = new TextField(lang().t("menu.search"), 32, this::filter);
        search.bounds(panelX + panelW - 130, panelY + 8, 122, 16);
        widgets.add(search);
        float by = panelY + panelH - 24;
        widgets.add(
                new Button(
                                () -> lang().t("menu.editHud"),
                                true,
                                () -> host.open(new HudEditorScreen(core, this)))
                        .bounds(panelX + 8, by, 90, 16));
        widgets.add(
                new Button(
                                () ->
                                        lang().t(
                                                        "menu.profile",
                                                        "name",
                                                        core.config().activeProfile()),
                                false,
                                () -> host.open(new ProfilesScreen(core, this)))
                        .bounds(panelX + 104, by, 110, 16));
        widgets.add(
                new Button(() -> lang().t("menu.close"), false, () -> host.close())
                        .bounds(panelX + panelW - 68, by, 60, 16));
        filter(search.text());
    }

    private float gridTop() {
        return panelY + 32;
    }

    private float gridBottom() {
        return panelY + panelH - 30;
    }

    private int columns() {
        return Math.max(1, (int) ((panelW - GAP) / (CARD_W + GAP)));
    }

    private float cardX(int i) {
        int cols = columns();
        float total = cols * CARD_W + (cols - 1) * GAP;
        return panelX + (panelW - total) / 2 + (i % cols) * (CARD_W + GAP);
    }

    private float cardY(int i) {
        return gridTop() + (i / columns()) * (CARD_H + GAP) - scroll;
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        r.fillRect(0, 0, width, height, 0x88000000);
        r.fillRoundedRect(panelX, panelY, panelW, panelH, 6, Theme.BG);
        r.drawText("RIXS", panelX + 10, panelY + 12, Theme.TEXT, false);
        r.drawText("CLIENT", panelX + 12 + r.textWidth("RIXS"), panelY + 12, Theme.ACCENT, false);
        for (int i = 0; i < shown.size(); i++) {
            float x = cardX(i);
            float y = cardY(i);
            // Só cards inteiros (o resto aparece rolando).
            if (y < gridTop() - 0.5f || y + CARD_H > gridBottom() + 0.5f) {
                continue;
            }
            Module m = shown.get(i);
            boolean hover =
                    mx >= x && mx < x + CARD_W && my >= y && my < y + CARD_H && my < gridBottom();
            r.fillRoundedRect(x, y, CARD_W, CARD_H, 4, hover ? Theme.SURFACE3 : Theme.SURFACE2);
            if (m.isEnabled()) {
                r.fillRoundedRect(x, y + CARD_H - 3, CARD_W, 3, 1, Theme.ACCENT);
            }
            String name = lang().t(m.nameKey());
            r.drawText(fit(r, name, CARD_W - 10), x + 5, y + 6, Theme.TEXT, false);
            r.drawText(
                    fit(r, lang().t(m.category().key()), CARD_W - 10),
                    x + 5,
                    y + 18,
                    Theme.MUTED,
                    false);
            boolean blockedHere = core.isBlocked(m.id());
            String state =
                    blockedHere
                            ? lang().t("menu.blocked")
                            : m.isEnabled() ? lang().t("menu.on") : lang().t("menu.off");
            r.drawText(
                    state,
                    x + 5,
                    y + CARD_H - 15,
                    blockedHere ? Theme.WARNING : m.isEnabled() ? Theme.SUCCESS : Theme.MUTED,
                    false);
            if (!m.settings().isEmpty()) {
                r.drawText(
                        "⚙",
                        x + CARD_W - 11,
                        y + CARD_H - 15,
                        hover ? Theme.TEXT : Theme.MUTED,
                        false);
            }
        }
        if (shown.isEmpty()) {
            r.drawCenteredText(
                    lang().t("menu.noResults"),
                    panelX + panelW / 2,
                    gridTop() + 20,
                    Theme.MUTED,
                    false);
        }
        super.render(r, mx, my);
    }

    private static String fit(Renderer2D r, String s, float max) {
        if (r.textWidth(s) <= max) {
            return s;
        }
        String t = s;
        while (t.length() > 1 && r.textWidth(t + "…") > max) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "…";
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        if (my >= gridTop() && my <= gridBottom()) {
            for (int i = 0; i < shown.size(); i++) {
                float x = cardX(i);
                float y = cardY(i);
                boolean whole = y >= gridTop() - 0.5f && y + CARD_H <= gridBottom() + 0.5f;
                if (whole && mx >= x && mx < x + CARD_W && my >= y && my < y + CARD_H) {
                    Module m = shown.get(i);
                    boolean gear = mx > x + CARD_W - 16 && my > y + CARD_H - 18;
                    if ((button == 1 || gear) && !m.settings().isEmpty()) {
                        host.open(new ModuleSettingsScreen(core, m, this));
                    } else if (button == 0) {
                        if (core.isBlocked(m.id())) {
                            core.game()
                                    .notify(
                                            lang().t(
                                                            "notify.blockedOnServer",
                                                            "name",
                                                            lang().t(m.nameKey())));
                        } else {
                            m.toggle();
                            core.save();
                        }
                    }
                    return;
                }
            }
        }
        super.mouseClicked(mx, my, button);
    }

    @Override
    public void scrolled(float mx, float my, int amount) {
        int rows = (shown.size() + columns() - 1) / columns();
        int visibleRows = Math.max(1, (int) ((gridBottom() - gridTop() + GAP) / (CARD_H + GAP)));
        float max = Math.max(0, (rows - visibleRows) * (CARD_H + GAP));
        // Rola uma linha de cards por vez.
        scroll = Math.max(0, Math.min(max, scroll - Math.signum(amount) * (CARD_H + GAP)));
    }

    @Override
    public void keyTyped(char c, int key) {
        if (!search.focused() && c >= ' ' && key != KEY_ESCAPE) {
            search.focus(true);
        }
        super.keyTyped(c, key);
    }

    @Override
    public void onClose() {
        core.save();
    }
}
