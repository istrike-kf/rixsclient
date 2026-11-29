package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.i18n.Lang;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.render.Renderer2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Configurações do client (Right Shift): janela com barra lateral de categorias, busca e cards
 * animados. Clique no card liga/desliga; botão direito ou a engrenagem abre as configurações.
 */
public final class ModMenuScreen extends UiScreen {
    private final RixsCore core;
    private TextField search;
    private final List<Module> shown = new ArrayList<>();
    private final Map<Module, float[]> anim = new HashMap<>(); // {hover, ligado}
    private Category category; // nulo = todos
    private float scroll;
    private float scrollTarget;
    private long opened;
    private long filtered;
    private long last = Fx.now();
    private float catIndicator = -1;
    private float wx;
    private float wy;
    private float ww;
    private float wh;
    private static final float SIDEBAR = 92;
    private static final float CARD_H = 46;
    private static final float GAP = 6;

    public ModMenuScreen(RixsCore core) {
        this.core = core;
    }

    private Lang lang() {
        return core.lang();
    }

    /** Palavras extras para a busca ("teclas" encontra Keystrokes). */
    private boolean matches(Module m, String q) {
        if (category != null && m.category() != category) {
            return false;
        }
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
        scrollTarget = 0;
        filtered = Fx.now();
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        ww = Math.min(width - 20, 440);
        wh = Math.min(height - 20, 270);
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;
        search = new TextField(lang().t("menu.search"), 32, this::filter);
        search.bounds(wx + ww - 132, wy + 10, 122, 16);
        widgets.add(search);
        float bx = wx + 8;
        float bw = SIDEBAR - 16;
        widgets.add(
                new Button(
                                () -> lang().t("menu.editHud"),
                                true,
                                () -> host.open(new HudEditorScreen(core, this)))
                        .bounds(bx, wy + wh - 46, bw, 16));
        widgets.add(
                new Button(
                                () ->
                                        lang().t(
                                                        "menu.profile",
                                                        "name",
                                                        core.config().activeProfile()),
                                false,
                                () -> host.open(new ProfilesScreen(core, this)))
                        .bounds(bx, wy + wh - 26, bw, 16));
        filter(search.text());
    }

    // ---------------------------------------------------------------- geometria

    private float gridX() {
        return wx + SIDEBAR + 10;
    }

    private float gridW() {
        return ww - SIDEBAR - 20;
    }

    private float gridTop() {
        return wy + 34;
    }

    private float gridBottom() {
        return wy + wh - 8;
    }

    private int columns() {
        return Math.max(1, (int) ((gridW() + GAP) / (100 + GAP)));
    }

    private float cardW() {
        int c = columns();
        return (gridW() - (c - 1) * GAP) / c;
    }

    private float cardX(int i) {
        return gridX() + (i % columns()) * (cardW() + GAP);
    }

    private float cardY(int i) {
        return gridTop() + (i / columns()) * (CARD_H + GAP) - scroll;
    }

    private float maxScroll() {
        int rows = (shown.size() + columns() - 1) / columns();
        return Math.max(0, rows * (CARD_H + GAP) - GAP - (gridBottom() - gridTop()));
    }

    private static final Category[] CATS = Category.values();

    private float catY(int index) {
        return wy + 40 + index * 15;
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        scroll = Fx.approach(scroll, scrollTarget, dt, 16);
        float open = Fx.easeOutCubic(Fx.progress(opened, 0, 320));

        r.fillRect(0, 0, width, height, Fx.fade(0x99000000, open));
        Fx.vignette(r, width, height, 0.6f * open);

        r.push();
        float s = 0.94f + 0.06f * open;
        r.translate(width / 2, height / 2);
        r.scale(s);
        r.translate(-width / 2, -height / 2);

        // Janela.
        r.drawGlow(wx + ww / 2, wy + wh / 2, ww * 0.7f, Fx.fade(0x26FF2D55, open));
        r.fillRoundedRect(wx, wy, ww, wh, 6, Fx.fade(0xF60C0C10, open));
        r.fillRoundedRect(wx, wy, SIDEBAR, wh, 6, Fx.fade(0xFF111116, open));
        r.fillRect(wx + SIDEBAR - 6, wy, 6, wh, Fx.fade(0xFF111116, open));
        r.fillRect(wx + SIDEBAR, wy + 8, 1, wh - 16, 0x14FFFFFF);
        r.outlineRect(wx, wy, ww, wh, 0x10FFFFFF);

        // Cabeçalho da barra lateral.
        r.drawImage("logo", wx + 8, wy + 9, 16, 16);
        r.drawText("RIXS", wx + 28, wy + 10, 0xFFFFFFFF, true);
        r.drawText("CLIENT", wx + 28, wy + 19, Theme.ACCENT, false);

        // Categorias ("Todos" fica no índice 0).
        int selected = category == null ? 0 : category.ordinal() + 1;
        float target = catY(selected);
        catIndicator = catIndicator < 0 ? target : Fx.approach(catIndicator, target, dt, 18);
        r.fillRoundedRect(wx + 6, catIndicator - 2, SIDEBAR - 12, 13, 3, 0xFF1E1E26);
        r.fillRoundedRect(wx + 6, catIndicator - 2, 2, 13, 1, Theme.ACCENT);
        for (int i = 0; i <= CATS.length; i++) {
            String label = i == 0 ? lang().t("menu.all") : lang().t(CATS[i - 1].key());
            boolean hov =
                    mx >= wx + 6 && mx < wx + SIDEBAR - 6 && my >= catY(i) - 2 && my < catY(i) + 11;
            int color = i == selected ? 0xFFFFFFFF : hov ? 0xFFDADAE0 : 0xFF8A8A95;
            r.drawText(label, wx + 14, catY(i), color, false);
        }

        // Título da categoria e contagem.
        String title = category == null ? lang().t("menu.all") : lang().t(category.key());
        r.push();
        r.translate(gridX(), wy + 11);
        r.scale(1.25f);
        r.drawText(title, 0, 0, 0xFFFFFFFF, true);
        r.pop();
        r.drawText(
                lang().t("menu.count", "n", shown.size()),
                gridX() + r.textWidth(title) * 1.25f + 6,
                wy + 14,
                0xFF6E6E78,
                false);

        // Cards.
        r.scissor(gridX() - 4, gridTop() - 2, gridW() + 8, gridBottom() - gridTop() + 4);
        float cw = cardW();
        long start = Math.max(opened, filtered);
        for (int i = 0; i < shown.size(); i++) {
            float x = cardX(i);
            float y = cardY(i);
            if (y + CARD_H < gridTop() - 4 || y > gridBottom() + 4) {
                continue;
            }
            float appear = Fx.easeOutCubic(Fx.progress(start, Math.min(i, 16) * 22L, 360));
            if (appear <= 0.001f) {
                continue;
            }
            renderCard(r, shown.get(i), x, y + (1 - appear) * 10, cw, mx, my, dt, appear);
        }
        r.endScissor();
        if (shown.isEmpty()) {
            r.drawCenteredText(
                    lang().t("menu.noResults"),
                    gridX() + gridW() / 2,
                    gridTop() + 30,
                    Theme.MUTED,
                    false);
        }
        // Barra de rolagem.
        float max = maxScroll();
        if (max > 0) {
            float track = gridBottom() - gridTop();
            float bar = Math.max(20, track * track / (track + max));
            float by = gridTop() + (track - bar) * (scroll / max);
            r.fillRoundedRect(wx + ww - 5, by, 2, bar, 1, 0x40FFFFFF);
        }
        super.render(r, mx, my);
        r.pop();
    }

    private void renderCard(
            Renderer2D r,
            Module m,
            float x,
            float y,
            float w,
            float mx,
            float my,
            float dt,
            float alpha) {
        float[] a = anim.get(m);
        if (a == null) {
            a = new float[] {0, m.isEnabled() ? 1 : 0};
            anim.put(m, a);
        }
        boolean hover =
                mx >= x
                        && mx < x + w
                        && my >= y
                        && my < y + CARD_H
                        && my >= gridTop()
                        && my <= gridBottom();
        a[0] = Fx.approach(a[0], hover ? 1 : 0, dt, 14);
        a[1] = Fx.approach(a[1], m.isEnabled() ? 1 : 0, dt, 16);
        float hv = a[0];
        float on = a[1];
        boolean blocked = core.isBlocked(m.id());
        float top = y - hv * 1.5f;
        if (hv > 0.02f) {
            r.drawGlow(x + w / 2, top + CARD_H / 2, w * 0.6f, Fx.fade(0x22FF2D55, hv * alpha));
        }
        r.fillRoundedRect(x, top, w, CARD_H, 4, Fx.fade(Fx.mix(0xFF16161C, 0xFF1F1F27, hv), alpha));
        r.outlineRect(
                x, top, w, CARD_H, Fx.fade(Fx.mix(0x12FFFFFF, Theme.ACCENT, on * 0.55f), alpha));
        // Inicial do módulo num quadrado que acende quando ligado.
        String name = lang().t(m.nameKey());
        r.fillRoundedRect(
                x + 6,
                top + 6,
                16,
                16,
                3,
                Fx.fade(Fx.mix(0xFF25252E, Theme.ACCENT_STRONG, on), alpha));
        r.drawCenteredText(
                name.substring(0, 1).toUpperCase(Locale.ROOT),
                x + 14,
                top + 10,
                Fx.fade(0xFFFFFFFF, alpha),
                false);
        r.drawText(fit(r, name, w - 32), x + 27, top + 6, Fx.fade(0xFFFFFFFF, alpha), false);
        r.drawText(
                fit(r, lang().t(m.category().key()), w - 32),
                x + 27,
                top + 16,
                Fx.fade(0xFF6E6E78, alpha),
                false);
        // Rodapé: estado e interruptor.
        String state =
                blocked
                        ? lang().t("menu.blocked")
                        : m.isEnabled() ? lang().t("menu.on") : lang().t("menu.off");
        int stateColor = blocked ? Theme.WARNING : Fx.mix(0xFF6E6E78, Theme.SUCCESS, on);
        r.drawText(state, x + 6, top + CARD_H - 13, Fx.fade(stateColor, alpha), false);
        float sw = 18;
        float sh = 9;
        float sx = x + w - sw - 6;
        float sy = top + CARD_H - 14;
        r.fillRoundedRect(
                sx, sy, sw, sh, 4, Fx.fade(Fx.mix(0xFF2A2A33, Theme.ACCENT_STRONG, on), alpha));
        r.fillRoundedRect(
                sx + 1.5f + (sw - sh) * on,
                sy + 1.5f,
                sh - 3,
                sh - 3,
                3,
                Fx.fade(0xFFFFFFFF, alpha));
        if (!m.settings().isEmpty()) {
            r.drawText(
                    "⚙", sx - 12, sy, Fx.fade(hv > 0.5f ? 0xFFFFFFFF : 0xFF6E6E78, alpha), false);
        }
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

    // ---------------------------------------------------------------- entrada

    @Override
    public void mouseClicked(float mx, float my, int button) {
        for (int i = 0; i <= CATS.length; i++) {
            if (mx >= wx + 6 && mx < wx + SIDEBAR - 6 && my >= catY(i) - 2 && my < catY(i) + 11) {
                category = i == 0 ? null : CATS[i - 1];
                filter(search.text());
                return;
            }
        }
        if (my >= gridTop() && my <= gridBottom()) {
            float cw = cardW();
            for (int i = 0; i < shown.size(); i++) {
                float x = cardX(i);
                float y = cardY(i);
                if (mx >= x && mx < x + cw && my >= y && my < y + CARD_H) {
                    Module m = shown.get(i);
                    boolean gear = mx > x + cw - 38 && mx < x + cw - 24 && my > y + CARD_H - 16;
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
        scrollTarget =
                Math.max(
                        0,
                        Math.min(maxScroll(), scrollTarget - Math.signum(amount) * (CARD_H + GAP)));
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
