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
    private static final float SIDEBAR = 104;
    private static final float CARD_H = 74;
    private static final float GAP = 7;

    /** Ícone de cada módulo (assets/rixsclient/textures/ui). */
    private static final Map<String, String> ICONS = new HashMap<>();

    static {
        String[][] m = {
            {"hudstyle", "hud"},
            {"fps", "fpshud"},
            {"cps", "cps"},
            {"ping", "ping"},
            {"keystrokes", "keystrokes"},
            {"armorstatus", "armorhud"},
            {"potionstatus", "potions"},
            {"coordinates", "coords"},
            {"togglesprint", "sprint"},
            {"zoom", "zoom"},
            {"crosshair", "crosshair"},
            {"performance", "performance"},
            {"compass", "direction"},
            {"clock", "clock"},
            {"server", "serveraddress"},
            {"memory", "memory"},
            {"itemcounter", "itemcounter"},
            {"combo", "combo"},
            {"reach", "reach"},
            {"speed", "arrow"},
            {"turbo", "turbo"},
            {"packdisplay", "packdisplay"},
            {"saturation", "saturation"},
            {"stopwatch", "stopwatch"},
            {"togglesneak", "keys"},
            {"fullbright", "fullbright"},
            {"chat", "chat"},
            {"scoreboard", "scoreboard"},
            {"blockoutline", "blockoutline"},
            {"timechanger", "time"},
            {"lowfire", "visual"},
            {"perspective", "perspective"},
            {"chunkborders", "chunkborders"},
            {"ownnametag", "nametags"},
            {"minigame", "pvp"},
            {"autogg", "autotext"},
            {"freelook", "move"},
            {"hitboxes", "hitbox"},
            {"waypoints", "waypoints"},
            {"durability", "memorize"},
            {"streamer", "nickhider"},
            {"pingtab", "ping"},
            {"bossbar", "bossbar"},
            {"nohurtcam", "hurtcam"},
            {"fovchanger", "fov"},
            {"glintcolor", "glintcolor"},
            {"hitcolor", "hitcolor"},
            {"itemphysics", "itemphysics"},
            {"motionblur", "visual"},
            {"menublur", "menublur"},
            {"particles", "hitparticles"},
            {"shinypots", "shinypots"},
            {"oldanimations", "visuals17"},
            {"autotext", "autotext"},
            {"theme", "smart"},
            {"cosmetics", "cosmetics"},
            {"mainmenu", "title"},
            {"emotes", "skin"}
        };
        for (String[] e : m) {
            ICONS.put(e[0], e[1]);
        }
    }

    private static final String[] CAT_ICONS = {
        "all", "hud", "pvp", "sprint", "perspective", "visual", "performance", "utility"
    };

    static String icon(String moduleId) {
        String i = ICONS.get(moduleId);
        return "ui/" + (i == null ? "general" : i);
    }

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
        ww = Math.min(width - 16, 470);
        wh = Math.min(height - 16, 290);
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
        return Math.max(1, (int) ((gridW() + GAP) / (84 + GAP)));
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
        return wy + 44 + index * 17;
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
        r.drawNineSlice("ui/sprites/panel", wx, wy, ww, wh, 30, 12, Fx.fade(0xFFFFFFFF, open));
        r.fillRect(wx + SIDEBAR, wy + 10, 1, wh - 20, 0x14FFFFFF);

        // Cabeçalho da barra lateral.
        r.drawGlow(wx + 18, wy + 18, 22, 0x33FF2D55);
        r.drawImage("logo", wx + 9, wy + 9, 18, 18);
        r.drawSmooth("Rixs", wx + 31, wy + 9, 0xFFFFFFFF, 10, true);
        r.drawSmooth("CLIENT", wx + 31, wy + 20, Theme.ACCENT, 6, true);

        // Abas ("Todos" fica no índice 0).
        int selected = category == null ? 0 : category.ordinal() + 1;
        float target = catY(selected);
        catIndicator = catIndicator < 0 ? target : Fx.approach(catIndicator, target, dt, 18);
        r.fillGradientH(wx + 8, catIndicator - 3, SIDEBAR - 16, 15, 0x30FF2D55, 0);
        for (int i = 0; i <= CATS.length; i++) {
            String label = i == 0 ? lang().t("menu.all") : lang().t(CATS[i - 1].key());
            boolean hov =
                    mx >= wx + 6 && mx < wx + SIDEBAR - 6 && my >= catY(i) - 3 && my < catY(i) + 12;
            int color = i == selected ? 0xFFFFFFFF : hov ? 0xFFDADAE0 : 0xFF8A8A95;
            String tab =
                    i == selected
                            ? "ui/sprites/tab_on"
                            : hov ? "ui/sprites/tab_hover" : "ui/sprites/tab";
            r.drawImage(tab, wx + 9, catY(i) - 3, 15, 15);
            r.drawImage("ui/" + CAT_ICONS[i], wx + 12.5f, catY(i) + 0.5f, 8, 8, 0xFFFFFFFF);
            r.drawSmooth(label, wx + 28, catY(i) - 0.5f, color, 8, i == selected);
        }

        // Título da categoria e contagem.
        String title = category == null ? lang().t("menu.all") : lang().t(category.key());
        float tw = r.drawSmooth(title, gridX(), wy + 9, 0xFFFFFFFF, 14, true);
        r.drawImage("ui/sprites/glow_line", gridX(), wy + 26, Math.max(60, tw + 20), 2);
        r.drawSmooth(
                lang().t("menu.count", "n", shown.size()),
                gridX() + tw + 6,
                wy + 14,
                0xFF6E6E78,
                7,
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
        float top = y - hv * 2f;
        // Cards com sprites (borda em degradê quando ligado).
        if (on > 0.02f) {
            r.drawGlow(x + w / 2, top + CARD_H / 2, w * 0.75f, Fx.fade(0x30FF2D55, on * alpha));
        }
        r.drawNineSlice(
                hv > 0.5f ? "ui/sprites/card_hover" : "ui/sprites/card",
                x,
                top,
                w,
                CARD_H,
                24,
                9,
                Fx.fade(0xFFFFFFFF, alpha));
        if (on > 0.02f) {
            r.drawNineSlice(
                    "ui/sprites/card_on",
                    x,
                    top,
                    w,
                    CARD_H,
                    24,
                    9,
                    Fx.fade(0xFFFFFFFF, on * alpha));
        }
        // Ícone grande.
        float is = 24;
        int iconColor = Fx.fade(Fx.mix(0xFFBFBFC8, 0xFFFFFFFF, Math.max(on, hv)), alpha);
        if (on > 0.02f) {
            r.drawGlow(x + w / 2, top + 20, 18, Fx.fade(0x55FF2D55, on * alpha));
        }
        r.drawImage(icon(m.id()), x + w / 2 - is / 2, top + 8, is, is, iconColor);
        String name = fitSmooth(r, lang().t(m.nameKey()), w - 8, 7.5f);
        r.drawSmoothCentered(name, x + w / 2, top + 37, Fx.fade(0xFFFFFFFF, alpha), 7.5f, true);
        // Interruptor com ✓ / ✕ (ou aviso de bloqueado).
        float sw = 26;
        float sh = 12;
        float sx = x + w / 2 - sw / 2;
        float sy = top + CARD_H - sh - 8;
        if (blocked) {
            r.drawSmoothCentered(
                    lang().t("menu.blocked"),
                    x + w / 2,
                    sy + 2,
                    Fx.fade(Theme.WARNING, alpha),
                    6,
                    true);
        } else {
            r.drawImage(
                    "ui/sprites/bl_switch_off",
                    sx,
                    sy,
                    sw,
                    sh,
                    Fx.fade(0xFFFFFFFF, (1 - on) * alpha));
            r.drawImage("ui/sprites/bl_switch_on", sx, sy, sw, sh, Fx.fade(0xFFFFFFFF, on * alpha));
        }
        if (!m.settings().isEmpty()) {
            r.drawImage(
                    "ui/gear",
                    x + w - 13,
                    top + 5,
                    8,
                    8,
                    Fx.fade(hv > 0.5f ? 0xFFFFFFFF : 0xFF6E6E78, alpha));
        }
    }

    private static String fitSmooth(Renderer2D r, String s, float max, float size) {
        if (r.smoothWidth(s, size, true) <= max) {
            return s;
        }
        String t = s;
        while (t.length() > 1 && r.smoothWidth(t + "…", size, true) > max) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "…";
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
                    boolean gear = mx > x + cw - 16 && my < y + 16;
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
