package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.KeybindSetting;
import dev.rixsclient.common.setting.Setting;
import dev.rixsclient.render.Renderer2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Teclas e atalhos da Rixs: as teclas do Minecraft e as da Rixs juntas, por categoria. Clique na
 * tecla e aperte a nova (botões do mouse também valem nas do jogo); Esc cancela, Backspace deixa
 * sem tecla. Teclas repetidas ficam vermelhas e dizem com quem conflitam; cada linha pode voltar ao
 * padrão.
 */
public final class KeybindsScreen extends UiScreen {
    /** Uma tecla configurável. */
    public static final class Bind {
        final String category;
        final Supplier<String> name;
        final IntSupplier code;
        final int def;
        final IntConsumer set;
        final boolean mouse;

        public Bind(
                String category,
                Supplier<String> name,
                IntSupplier code,
                int def,
                IntConsumer set,
                boolean mouse) {
            this.category = category;
            this.name = name;
            this.code = code;
            this.def = def;
            this.set = set;
            this.mouse = mouse;
        }
    }

    /** O que só o adaptador do jogo sabe fazer. */
    public interface Source {
        /** Teclas do Minecraft (com o nome da categoria já traduzido). */
        List<Bind> minecraft();

        /** Nome de uma tecla (ou botão do mouse, código negativo). */
        String keyName(int code);

        boolean inWorld();

        void save();

        void back();
    }

    private static final int KEY_BACKSPACE = 14;
    private static final int KEY_DELETE = 211;
    private static final float SIDEBAR = 108;
    private static final float ROW = 20;
    private final RixsCore core;
    private final Source source;
    private final List<Bind> all = new ArrayList<>();
    private final List<String> cats = new ArrayList<>();
    private final List<Object> shown = new ArrayList<>(); // String (título) ou Bind
    private final Map<Bind, float[]> anim = new HashMap<>();
    private final Map<Object, Float> rowY = new HashMap<>();
    private int cat;
    private float catSlide = -1;
    private float scroll;
    private float scrollTarget;
    private long opened;
    private long changed;
    private long last = Fx.now();
    private Bind waiting;
    private TextField search;

    public KeybindsScreen(RixsCore core, Source source) {
        this.core = core;
        this.source = source;
    }

    private String t(String k) {
        return core.lang().t(k);
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        all.clear();
        all.addAll(source.minecraft());
        all.addAll(rixsBinds());
        cats.clear();
        cats.add(t("keys.all"));
        for (Bind b : all) {
            if (!cats.contains(b.category)) {
                cats.add(b.category);
            }
        }
        String q = search == null ? "" : search.text();
        search =
                new TextField(
                        t("keys.search"),
                        30,
                        s -> {
                            scroll = 0;
                            scrollTarget = 0;
                            changed = Fx.now();
                        });
        search.setText(q);
        search.bounds(width - pad() - 130, pad() + 2, 130, 15);
        widgets.add(search);
        widgets.add(
                new Button(() -> t("keys.resetAll"), false, this::resetAll)
                        .bounds(pad(), height - pad() - 15, SIDEBAR, 15));
        widgets.add(
                new Button(() -> t("menu.done"), true, this::done)
                        .bounds(width - pad() - 90, height - pad() - 15, 90, 15));
    }

    /** Teclas da Rixs: liga/desliga de módulos com tecla e as teclas das opções (zoom...). */
    private List<Bind> rixsBinds() {
        List<Bind> out = new ArrayList<>();
        String c = "Rixs Client";
        for (Module m : core.modules().all()) {
            KeybindSetting tk = m.toggleKey();
            if (tk != null && (tk.defaultValue() != KeybindSetting.NONE || tk.isBound())) {
                out.add(
                        new Bind(
                                c,
                                () -> t(m.nameKey()),
                                tk::get,
                                tk.defaultValue(),
                                v -> tk.set(v),
                                false));
            }
            for (Setting<?> s : m.settings()) {
                if (s instanceof KeybindSetting && s != tk) {
                    KeybindSetting k = (KeybindSetting) s;
                    out.add(
                            new Bind(
                                    c,
                                    () -> {
                                        String sl = t(k.nameKey(m.id()));
                                        return sl.equalsIgnoreCase(t("keys.keyWord"))
                                                ? t(m.nameKey())
                                                : t(m.nameKey()) + " · " + sl;
                                    },
                                    k::get,
                                    k.defaultValue(),
                                    v -> k.set(v),
                                    false));
                }
            }
        }
        return out;
    }

    private float pad() {
        return Math.max(12, width * 0.04f);
    }

    private float contentX() {
        return pad() + SIDEBAR + 12;
    }

    private float contentW() {
        return width - contentX() - pad() - 6;
    }

    private float top() {
        return pad() + 48;
    }

    private float bottom() {
        return height - pad() - 22;
    }

    private float catY(int i) {
        return top() + 6 + i * 15;
    }

    private void done() {
        source.save();
        core.save();
        source.back();
    }

    private void resetAll() {
        for (Bind b : all) {
            b.set.accept(b.def);
        }
        source.save();
        core.save();
        Fx.toast(t("keys.resetDone"));
    }

    private boolean searching() {
        return search != null && !search.text().trim().isEmpty();
    }

    /** Quem mais usa a mesma tecla (nome), ou nulo. */
    private String conflict(Bind b) {
        int code = b.code.getAsInt();
        if (code == 0) {
            return null;
        }
        for (Bind o : all) {
            if (o != b && o.code.getAsInt() == code) {
                return o.name.get() + " (" + o.category + ")";
            }
        }
        return null;
    }

    private void buildShown() {
        shown.clear();
        String q = searching() ? search.text().trim().toLowerCase(Locale.ROOT) : "";
        Map<String, List<Bind>> groups = new LinkedHashMap<>();
        for (Bind b : all) {
            if (!searching() && cat > 0 && !b.category.equals(cats.get(cat))) {
                continue;
            }
            if (!q.isEmpty()
                    && !(b.name.get() + " " + keyName(b.code.getAsInt()))
                            .toLowerCase(Locale.ROOT)
                            .contains(q)) {
                continue;
            }
            groups.computeIfAbsent(b.category, k -> new ArrayList<>()).add(b);
        }
        for (Map.Entry<String, List<Bind>> g : groups.entrySet()) {
            if (cat == 0 || searching()) {
                shown.add(g.getKey());
            }
            shown.addAll(g.getValue());
        }
    }

    private float h(Object o) {
        if (o instanceof String) {
            return 15;
        }
        return conflict((Bind) o) != null ? 26 : ROW;
    }

    private float maxScroll() {
        float total = 0;
        for (Object o : shown) {
            total += h(o) + 3;
        }
        return Math.max(0, total - (bottom() - top() - 4));
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 320));
        buildShown();
        scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget));
        scroll = Fx.approach(scroll, scrollTarget, dt, 16);
        if (source.inWorld()) {
            Fx.overlay(r, width, height);
        } else {
            Fx.background(r, width, height, 1f);
        }
        r.fillRect(0, 0, width, height, Fx.fade(0x50000000, p));
        Rx.header(r, pad() + (1 - p) * -12, pad(), t("keys.title"), t("keys.subtitle"), p);

        // Barra lateral.
        float sx = pad();
        float sh = cats.size() * 15 + 12;
        Rx.chamfer(r, sx, top(), SIDEBAR, sh, 8, Rx.TL | Rx.BR, Fx.fade(0xC00E0F14, p));
        Rx.chamferStroke(r, sx, top(), SIDEBAR, sh, 8, Rx.TL | Rx.BR, Fx.fade(Rx.LINE, p));
        if (!searching()) {
            float target = catY(cat);
            catSlide = catSlide < 0 ? target : Fx.approach(catSlide, target, dt, 18);
            Rx.slantedH(r, sx + 4, catSlide - 3, SIDEBAR - 8, 13, Fx.fade(0x55FF2E4D, p), 0);
            Rx.slanted(r, sx + 4, catSlide - 3, 3, 13, Fx.fade(Rx.RED, p));
        }
        for (int i = 0; i < cats.size(); i++) {
            float cy = catY(i);
            boolean hov = mx >= sx && mx < sx + SIDEBAR && my >= cy - 3 && my < cy + 10;
            boolean sel = i == cat && !searching();
            int col = sel ? Rx.WHITE : hov ? 0xFFD8D9E0 : Rx.MUTED;
            int conflicts = 0;
            for (Bind b : all) {
                if ((i == 0 || b.category.equals(cats.get(i))) && conflict(b) != null) {
                    conflicts++;
                }
            }
            r.drawSmooth(
                    fit(r, cats.get(i), SIDEBAR - 30, 6.5f),
                    sx + 13,
                    cy - 0.5f,
                    Fx.fade(col, p),
                    6.5f,
                    sel);
            if (conflicts > 0) {
                String n = String.valueOf(conflicts);
                float nw = r.smoothWidth(n, 5, true) + 12;
                Rx.slanted(r, sx + SIDEBAR - nw - 8, cy - 1, nw, 9, Fx.fade(Rx.RED_DEEP, p));
                r.drawSmooth(
                        n,
                        sx + SIDEBAR - nw / 2 - 8 - r.smoothWidth(n, 5, true) / 2 + 1,
                        cy + 0.5f,
                        Fx.fade(Rx.WHITE, p),
                        5,
                        true);
            }
        }

        // Lista.
        float cx = contentX();
        float cw = contentW();
        String title = searching() ? t("keys.results") : cats.get(cat);
        Fx.drawSpaced(
                r, title.toUpperCase(Locale.ROOT), cx, top() - 14, Fx.fade(Rx.WHITE, p), 8, 2);
        r.fillRect(cx, top() - 3, cw, 1, Fx.fade(Rx.LINE, p));
        Rx.slanted(r, cx, top() - 3.5f, 36, 2, Fx.fade(Rx.RED, p));
        r.scissor(cx - 2, top() + 1, cw + 4, bottom() - top() - 1);
        float y = top() + 5 - scroll;
        rowY.clear();
        long start = Math.max(opened, changed);
        int i = 0;
        for (Object o : shown) {
            float hh = h(o);
            rowY.put(o, y);
            if (y + hh >= top() && y <= bottom()) {
                float a = p * Fx.easeOutCubic(Fx.progress(start, Math.min(i, 14) * 18L, 260));
                if (o instanceof String) {
                    Rx.label(
                            r,
                            ((String) o).toUpperCase(Locale.ROOT),
                            cx + 2,
                            y + 5,
                            5.5f,
                            Fx.fade(Rx.RED, a));
                } else {
                    drawBind(r, (Bind) o, cx, y, cw, hh, mx, my, dt, a);
                }
            }
            y += hh + 3;
            i++;
        }
        r.endScissor();
        if (shown.isEmpty()) {
            r.drawSmoothCentered(t("keys.noResults"), cx + cw / 2, top() + 30, Rx.MUTED, 7, false);
        }
        float max = maxScroll();
        if (max > 0) {
            float trackH = bottom() - top();
            float bar = Math.max(20, trackH * trackH / (trackH + max));
            float by = top() + (trackH - bar) * (scroll / max);
            r.fillRect(cx + cw + 3, top(), 1, trackH, 0x14FFFFFF);
            r.fillRect(cx + cw + 2.5f, by, 2, bar, Rx.RED);
        }
        // Dica de captura (por cima do fim da lista).
        if (waiting != null) {
            String hint = t("keys.waitingHint");
            float hw = Math.min(cw, r.smoothWidth(hint, 6, false) + 20);
            float hx = cx + cw / 2 - hw / 2;
            float hy = bottom() - 18;
            Rx.chamfer(r, hx, hy, hw, 15, 4, Rx.TL | Rx.BR, 0xF82A0F17);
            Rx.chamferStroke(r, hx, hy, hw, 15, 4, Rx.TL | Rx.BR, Rx.RED);
            r.drawSmoothCentered(fit(r, hint, hw - 10, 6), cx + cw / 2, hy + 4, Rx.WHITE, 6, false);
        }
        super.render(r, mx, my);
    }

    private static final float CHIP_W = 78;

    private void drawBind(
            Renderer2D r,
            Bind b,
            float x,
            float y,
            float w,
            float h,
            float mx,
            float my,
            float dt,
            float a) {
        float[] an = anim.computeIfAbsent(b, k -> new float[1]);
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h && my >= top();
        an[0] = Fx.approach(an[0], hov ? 1 : 0, dt, 16);
        String conflict = conflict(b);
        boolean wait = b == waiting;
        Rx.chamfer(
                r, x, y, w, h, 5, Rx.TL | Rx.BR, Fx.fade(Fx.mix(Rx.CELL, Rx.CELL_HOVER, an[0]), a));
        Rx.chamferStroke(
                r,
                x,
                y,
                w,
                h,
                5,
                Rx.TL | Rx.BR,
                Fx.fade(conflict != null ? 0xFF6A1A2A : Fx.mix(0xFF202128, 0xFF3A3B44, an[0]), a));
        if (an[0] > 0.01f || conflict != null) {
            Rx.slanted(
                    r,
                    x + 1,
                    y + 3,
                    2,
                    h - 6,
                    Fx.fade(Rx.RED, a * Math.max(an[0], conflict != null ? 1 : 0)));
        }
        float ny = conflict != null ? y + 5 : y + (h - 7) / 2 - 0.5f;
        r.drawSmooth(
                fit(r, b.name.get(), w - CHIP_W - 70, 7),
                x + 10,
                ny,
                Fx.fade(0xFFF0F1F4, a),
                7,
                true);
        if (conflict != null) {
            r.drawSmooth(
                    fit(r, t("keys.conflict").replace("{name}", conflict), w - CHIP_W - 70, 5.5f),
                    x + 10,
                    y + 15.5f,
                    Fx.fade(0xFFFF6B80, a),
                    5.5f,
                    false);
        }
        // Tecla.
        float chx = x + w - 8 - CHIP_W;
        float chy = y + h / 2 - 7;
        boolean chHov = hov && mx >= chx && mx < chx + CHIP_W;
        String key =
                wait
                        ? t("keys.press")
                        : b.code.getAsInt() == 0 ? t("menu.noKey") : keyName(b.code.getAsInt());
        float pulse = wait ? 0.5f + 0.5f * (float) Math.sin(Fx.now() / 160.0) : 0;
        Rx.chamfer(
                r,
                chx,
                chy,
                CHIP_W,
                14,
                4,
                Rx.TL | Rx.BR,
                Fx.fade(
                        wait
                                ? Fx.mix(0xFF2A0F17, 0xFF4A1020, pulse)
                                : chHov ? 0xFF2A2B33 : 0xFF1C1D24,
                        a));
        Rx.chamferStroke(
                r,
                chx,
                chy,
                CHIP_W,
                14,
                4,
                Rx.TL | Rx.BR,
                Fx.fade(wait || chHov || conflict != null ? Rx.RED : Rx.LINE, a));
        r.drawSmoothCentered(
                fit(r, key.toUpperCase(Locale.ROOT), CHIP_W - 8, 6.5f),
                chx + CHIP_W / 2,
                chy + 3.5f,
                Fx.fade(b.code.getAsInt() == 0 && !wait ? Rx.MUTED : Rx.WHITE, a),
                6.5f,
                true);
        // Voltar ao padrão (só quando mudou).
        if (b.code.getAsInt() != b.def && !wait) {
            String rs = t("keys.default").toUpperCase(Locale.ROOT);
            float rw = r.smoothWidth(rs, 5, true) + 10;
            float rx = chx - rw - 4;
            boolean rh = hov && mx >= rx && mx < rx + rw;
            Rx.slanted(r, rx, chy + 2.5f, rw, 9, Fx.fade(rh ? Rx.RED_DEEP : 0xFF26272F, a));
            r.drawSmooth(rs, rx + 5, chy + 4.5f, Fx.fade(rh ? Rx.WHITE : 0xFFB4B5BE, a), 5, true);
        }
    }

    /** Nome amigável da tecla ("LMENU" vira "Alt esquerdo"). */
    private String keyName(int code) {
        String raw = source.keyName(code);
        String k = "keys.name." + raw.replace(' ', '_');
        String nice = t(k);
        return nice.equals(k) ? raw : nice;
    }

    private static String fit(Renderer2D r, String s, float max, float size) {
        if (r.smoothWidth(s, size, true) <= max) {
            return s;
        }
        String out = s;
        while (out.length() > 1 && r.smoothWidth(out + "…", size, true) > max) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "…";
    }

    private void assign(int code) {
        Bind b = waiting;
        waiting = null;
        b.set.accept(code);
        source.save();
        core.save();
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        if (waiting != null) {
            // Botão do mouse vira a tecla (só nas do Minecraft).
            if (waiting.mouse) {
                assign(button - 100);
            } else {
                waiting = null;
            }
            return;
        }
        if (search.hovered(mx, my)) {
            super.mouseClicked(mx, my, button);
            return;
        }
        search.focus(false);
        for (int i = 0; i < cats.size(); i++) {
            float cy = catY(i);
            if (mx >= pad() && mx < pad() + SIDEBAR && my >= cy - 3 && my < cy + 10) {
                search.setText("");
                cat = i;
                scroll = 0;
                scrollTarget = 0;
                changed = Fx.now();
                return;
            }
        }
        if (my >= top() && my <= bottom() && mx >= contentX() && mx <= contentX() + contentW()) {
            for (Object o : shown) {
                Float y = rowY.get(o);
                if (!(o instanceof Bind) || y == null || my < y || my >= y + h(o)) {
                    continue;
                }
                Bind b = (Bind) o;
                float chx = contentX() + contentW() - 8 - CHIP_W;
                if (b.code.getAsInt() != b.def && mx < chx && mx >= chx - 50) {
                    b.set.accept(b.def);
                    source.save();
                    core.save();
                } else {
                    waiting = b;
                }
                return;
            }
        }
        super.mouseClicked(mx, my, button);
    }

    @Override
    public void scrolled(float mx, float my, int amount) {
        if (waiting == null) {
            scrollTarget -= Math.signum(amount) * 40;
        }
    }

    @Override
    public void keyTyped(char c, int key) {
        if (waiting != null) {
            if (key == KEY_ESCAPE) {
                waiting = null;
            } else if (key == KEY_BACKSPACE || key == KEY_DELETE) {
                assign(0);
            } else {
                assign(key);
            }
            return;
        }
        if (key == KEY_ESCAPE) {
            if (searching()) {
                search.setText("");
                return;
            }
            done();
            return;
        }
        if (!search.focused() && c >= ' ') {
            search.focus(true);
        }
        search.keyTyped(c, key);
    }

    @Override
    public void onClose() {
        source.save();
        core.save();
    }
}
