package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Configurações do jogo pensadas pelo que o jogador quer fazer (desempenho, gráficos, tela, som...)
 * e não pela origem da opção. Cada opção tem nome em português e uma linha explicando o que faz;
 * desempenho começa com predefinições de um clique; busca no topo e FPS ao vivo para ver o efeito
 * na hora. As opções em si vêm do adaptador da versão.
 */
public final class GameSettingsScreen extends UiScreen {
    /** Uma linha da lista. */
    public abstract static class Entry {
        final Supplier<String> label;
        Supplier<String> desc;

        Entry(Supplier<String> label) {
            this.label = label;
        }

        /** Explicação curta embaixo do nome. */
        public Entry desc(Supplier<String> d) {
            this.desc = d;
            return this;
        }

        float height() {
            return desc != null ? 27 : 20;
        }
    }

    /** Liga/desliga. */
    public static final class Toggle extends Entry {
        final BooleanSupplier on;
        final Runnable flip;

        public Toggle(Supplier<String> label, BooleanSupplier on, Runnable flip) {
            super(label);
            this.on = on;
            this.flip = flip;
        }
    }

    /** Valor contínuo (0 a 1) com o texto do valor ao lado. */
    public static final class Slider extends Entry {
        final DoubleSupplier fraction;
        final DoubleConsumer set;
        final Supplier<String> value;

        public Slider(
                Supplier<String> label,
                DoubleSupplier fraction,
                DoubleConsumer set,
                Supplier<String> value) {
            super(label);
            this.fraction = fraction;
            this.set = set;
            this.value = value;
        }
    }

    /** Escolha entre valores (clique avança). */
    public static final class Cycle extends Entry {
        final Supplier<String> value;
        final Runnable next;

        public Cycle(Supplier<String> label, Supplier<String> value, Runnable next) {
            super(label);
            this.value = value;
            this.next = next;
        }
    }

    /** Abre uma tela (teclas, pacotes, opções completas do OptiFine...). */
    public static final class Link extends Entry {
        final Runnable open;

        public Link(Supplier<String> label, Runnable open) {
            super(label);
            this.open = open;
        }
    }

    /** Título de seção dentro da categoria. */
    public static final class Header extends Entry {
        public Header(Supplier<String> label) {
            super(label);
        }

        @Override
        float height() {
            return 16;
        }
    }

    /** Uma predefinição (ex.: "Máximo FPS"). */
    public static final class Preset {
        final Supplier<String> name;
        final Supplier<String> desc;
        final Runnable apply;

        public Preset(Supplier<String> name, Supplier<String> desc, Runnable apply) {
            this.name = name;
            this.desc = desc;
            this.apply = apply;
        }
    }

    /** Cartões de predefinição lado a lado; {@code current} diz qual está ativa (-1 = nenhuma). */
    public static final class Presets extends Entry {
        final List<Preset> presets;
        final IntSupplier current;

        public Presets(List<Preset> presets, IntSupplier current) {
            super(() -> "");
            this.presets = presets;
            this.current = current;
        }

        @Override
        float height() {
            return 38;
        }
    }

    /** Uma categoria da barra lateral. */
    public static final class Category {
        final String title;
        final String icon;
        final List<Entry> entries = new ArrayList<>();

        public Category(String title, String icon) {
            this.title = title;
            this.icon = icon;
        }

        public Category add(Entry e) {
            entries.add(e);
            return this;
        }

        public boolean isEmptyForAdapter() {
            for (Entry e : entries) {
                if (!(e instanceof Header)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** O que só o adaptador do jogo sabe fazer. */
    public interface Source {
        List<Category> categories();

        boolean inWorld();

        /** FPS atual (para ver o efeito das mudanças). */
        int fps();

        /** Grava as opções no disco. */
        void save();

        /** Voltar para a tela de onde veio. */
        void back();
    }

    private static final float SIDEBAR = 108;
    private static int lastCategory;
    private final RixsCore core;
    private final Source source;
    private List<Category> cats;
    private int cat;
    private float catSlide = -1;
    private float scroll;
    private float scrollTarget;
    private long opened;
    private long changed;
    private long last = Fx.now();
    private Slider dragging;
    private float dragX;
    private float dragW;
    private TextField search;
    private final Map<Entry, float[]> anim = new HashMap<>();
    private final Map<Entry, float[]> track = new HashMap<>();

    /** Linhas visíveis agora (categoria ou busca), com o nome da categoria de cada uma. */
    private final List<Entry> shown = new ArrayList<>();

    private final Map<Entry, String> origin = new HashMap<>();
    private final Map<Entry, Float> rowY = new HashMap<>();

    public GameSettingsScreen(RixsCore core, Source source) {
        this.core = core;
        this.source = source;
    }

    private String t(String k) {
        return core.lang().t(k);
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
        return top() + 6 + i * 16;
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        cats = source.categories();
        cat = Math.min(lastCategory, cats.size() - 1);
        String q = search == null ? "" : search.text();
        search =
                new TextField(
                        t("gameSettings.search"),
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
                new Button(() -> t("menu.done"), true, this::done)
                        .bounds(width - pad() - 90, height - pad() - 15, 90, 15));
    }

    private void done() {
        source.save();
        source.back();
    }

    private boolean searching() {
        return search != null && !search.text().trim().isEmpty();
    }

    /** Monta a lista visível: a categoria atual ou o resultado da busca em todas. */
    private void buildShown() {
        shown.clear();
        origin.clear();
        if (!searching()) {
            shown.addAll(cats.get(cat).entries);
            return;
        }
        String[] words = norm(search.text()).split("\\s+");
        for (Category c : cats) {
            for (Entry e : c.entries) {
                if (e instanceof Header || e instanceof Presets) {
                    continue;
                }
                String hay = norm(e.label.get() + " " + (e.desc == null ? "" : e.desc.get()));
                if (matches(hay, words)) {
                    shown.add(e);
                    origin.put(e, c.title);
                }
            }
        }
    }

    /** Minúsculas e sem acentos ("Nuvens" vira "nuvens"). */
    private static String norm(String s) {
        return java.text.Normalizer.normalize(
                        s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim();
    }

    /** Todas as palavras aparecem (tolera singular/plural: "nuvem" acha "nuvens"). */
    private static boolean matches(String hay, String[] words) {
        for (String w : words) {
            if (w.isEmpty()) {
                continue;
            }
            String stem = w.length() >= 4 ? w.substring(0, w.length() - 1) : w;
            if (!hay.contains(w) && !hay.contains(stem)) {
                return false;
            }
        }
        return true;
    }

    private float contentHeight() {
        float h = 0;
        for (Entry e : shown) {
            h += e.height() + 3;
        }
        return h;
    }

    private float maxScroll() {
        return Math.max(0, contentHeight() - (bottom() - top() - 4));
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
        Rx.header(
                r,
                pad() + (1 - p) * -12,
                pad(),
                t("gameSettings.title"),
                t("gameSettings.subtitle"),
                p);
        // FPS ao vivo (ao lado da busca).
        String fps = source.fps() + " FPS";
        float fw = r.smoothWidth(fps, 6.5f, true) + 14;
        float fx = width - pad() - 130 - fw - 6;
        Rx.slanted(r, fx, pad() + 3, fw, 13, Fx.fade(0xFF1C1D24, p));
        r.fillRect(fx + 6, pad() + 8.5f, 2, 2, Fx.fade(0xFF3DDC84, p));
        r.drawSmooth(fps, fx + 10, pad() + 5.5f, Fx.fade(Rx.WHITE, p), 6.5f, true);

        drawSidebar(r, mx, my, dt, p);

        // Título da área.
        float cx = contentX();
        float cw = contentW();
        String title =
                searching()
                        ? (shown.size() == 1
                                ? t("gameSettings.result1")
                                : t("gameSettings.results")
                                        .replace("{n}", String.valueOf(shown.size())))
                        : cats.get(cat).title;
        Fx.drawSpaced(
                r, title.toUpperCase(Locale.ROOT), cx, top() - 14, Fx.fade(Rx.WHITE, p), 8, 2);
        r.fillRect(cx, top() - 3, cw, 1, Fx.fade(Rx.LINE, p));
        Rx.slanted(r, cx, top() - 3.5f, 36, 2, Fx.fade(Rx.RED, p));

        // Linhas.
        r.scissor(cx - 2, top() + 1, cw + 4, bottom() - top() - 1);
        long start = Math.max(opened, changed);
        float y = top() + 5 - scroll;
        rowY.clear();
        int i = 0;
        for (Entry e : shown) {
            float h = e.height();
            rowY.put(e, y);
            if (y + h >= top() && y <= bottom()) {
                float appear = Fx.easeOutCubic(Fx.progress(start, Math.min(i, 12) * 20L, 280));
                r.push();
                r.translate((1 - appear) * 8, 0);
                drawRow(r, e, cx, y, cw, h, mx, my, dt, appear * p);
                r.pop();
            }
            y += h + 3;
            i++;
        }
        r.endScissor();
        if (shown.isEmpty()) {
            r.drawSmoothCentered(
                    t("gameSettings.noResults"), cx + cw / 2, top() + 30, Rx.MUTED, 7, false);
        }
        float max = maxScroll();
        if (max > 0) {
            float trackH = bottom() - top();
            float bar = Math.max(20, trackH * trackH / (trackH + max));
            float by = top() + (trackH - bar) * (scroll / max);
            r.fillRect(cx + cw + 3, top(), 1, trackH, 0x14FFFFFF);
            r.fillRect(cx + cw + 2.5f, by, 2, bar, Rx.RED);
        }
        super.render(r, mx, my);
    }

    private void drawSidebar(Renderer2D r, float mx, float my, float dt, float p) {
        float sx = pad();
        float sh = cats.size() * 16 + 12;
        Rx.chamfer(r, sx, top(), SIDEBAR, sh, 8, Rx.TL | Rx.BR, Fx.fade(0xC00E0F14, p));
        Rx.chamferStroke(r, sx, top(), SIDEBAR, sh, 8, Rx.TL | Rx.BR, Fx.fade(Rx.LINE, p));
        if (!searching()) {
            float target = catY(cat);
            catSlide = catSlide < 0 ? target : Fx.approach(catSlide, target, dt, 18);
            Rx.slantedH(r, sx + 4, catSlide - 3, SIDEBAR - 8, 14, Fx.fade(0x55FF2E4D, p), 0);
            Rx.slanted(r, sx + 4, catSlide - 3, 3, 14, Fx.fade(Rx.RED, p));
        }
        for (int i = 0; i < cats.size(); i++) {
            Category c = cats.get(i);
            float cy = catY(i);
            boolean hov = mx >= sx && mx < sx + SIDEBAR && my >= cy - 3 && my < cy + 11;
            boolean sel = i == cat && !searching();
            int col = sel ? Rx.WHITE : hov ? 0xFFD8D9E0 : Rx.MUTED;
            r.drawImage("ui/" + c.icon, sx + 12, cy, 8, 8, Fx.fade(col, p));
            r.drawSmooth(c.title, sx + 25, cy - 0.5f, Fx.fade(col, p), 7, sel);
        }
    }

    private void drawRow(
            Renderer2D r,
            Entry e,
            float x,
            float y,
            float w,
            float h,
            float mx,
            float my,
            float dt,
            float a) {
        if (e instanceof Header) {
            String l = e.label.get().toUpperCase(Locale.ROOT);
            Rx.label(r, l, x + 2, y + 6, 5.5f, Fx.fade(Rx.RED, a));
            return;
        }
        if (e instanceof Presets) {
            drawPresets(r, (Presets) e, x, y, w, h, mx, my, a);
            return;
        }
        float[] an = anim.computeIfAbsent(e, k -> new float[2]);
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h && my >= top();
        an[0] = Fx.approach(an[0], hov ? 1 : 0, dt, 16);
        float hv = an[0];
        Rx.chamfer(r, x, y, w, h, 5, Rx.TL | Rx.BR, Fx.fade(Fx.mix(Rx.CELL, Rx.CELL_HOVER, hv), a));
        Rx.chamferStroke(
                r, x, y, w, h, 5, Rx.TL | Rx.BR, Fx.fade(Fx.mix(0xFF202128, 0xFF3A3B44, hv), a));
        if (hv > 0.01f) {
            Rx.slanted(r, x + 1, y + 3, 2, h - 6, Fx.fade(Rx.RED, hv * a));
        }
        // Controle à direita (mede antes para o texto não passar por baixo).
        float right = x + w - 8;
        float controlW = controlWidth(r, e, w);
        float textW = w - controlW - 26;
        String origin = this.origin.get(e);
        if (e.desc != null) {
            r.drawSmooth(e.label.get(), x + 10, y + 5, Fx.fade(0xFFF0F1F4, a), 7, true);
            String d = e.desc.get();
            r.drawSmooth(
                    fit(r, d, textW, 5.5f), x + 10, y + 15.5f, Fx.fade(0xFF8A8B96, a), 5.5f, false);
        } else {
            r.drawSmooth(
                    e.label.get(), x + 10, y + (h - 7) / 2 - 0.5f, Fx.fade(0xFFF0F1F4, a), 7, true);
        }
        if (origin != null) {
            float lw = r.smoothWidth(e.label.get(), 7, true);
            r.drawSmooth(
                    origin.toUpperCase(Locale.ROOT),
                    x + 16 + lw,
                    y + (e.desc != null ? 6.5f : (h - 5) / 2),
                    Fx.fade(Rx.RED, a),
                    5,
                    true);
        }
        float cy = y + h / 2;
        if (e instanceof Toggle) {
            Toggle tg = (Toggle) e;
            an[1] = Fx.approach(an[1], tg.on.getAsBoolean() ? 1 : 0, dt, 18);
            Rx.toggle(r, right - 24, cy - 5, 24, 10, Fx.easeOutCubic(an[1]), a);
        } else if (e instanceof Slider) {
            Slider s = (Slider) e;
            String v = s.value.get();
            float vw = Math.max(34, r.smoothWidth(v, 6.5f, true));
            float sw = controlW - vw - 8;
            float sx = right - controlW;
            track.put(e, new float[] {sx, sw});
            r.fillRect(sx, cy - 0.5f, sw, 2, Fx.fade(0xFF26272F, a));
            float f = (float) Math.max(0, Math.min(1, s.fraction.getAsDouble()));
            r.fillGradientH(sx, cy - 0.5f, sw * f, 2, Fx.fade(Rx.RED_DEEP, a), Fx.fade(Rx.RED, a));
            Rx.slanted(r, sx + sw * f - 4.5f, cy - 5, 9, 10, Fx.fade(0xFFF4F5F8, a));
            r.drawSmooth(
                    v,
                    right - r.smoothWidth(v, 6.5f, true),
                    cy - 3.75f,
                    Fx.fade(Rx.WHITE, a),
                    6.5f,
                    true);
        } else if (e instanceof Cycle) {
            Cycle c = (Cycle) e;
            String v = c.value.get();
            float vw = controlW;
            float bx = right - vw;
            float by = cy - 6.5f;
            boolean ch = hov;
            Rx.chamfer(
                    r, bx, by, vw, 13, 4, Rx.TL | Rx.BR, Fx.fade(ch ? 0xFF2A2B33 : 0xFF1C1D24, a));
            Rx.chamferStroke(
                    r, bx, by, vw, 13, 4, Rx.TL | Rx.BR, Fx.fade(ch ? Rx.RED : Rx.LINE, a));
            int ac = Fx.fade(ch ? Rx.RED : Rx.MUTED, a);
            float my2 = by + 6.5f;
            r.fillPoly(new float[] {bx + 4, my2, bx + 8, my2 - 3, bx + 8, my2 + 3}, ac);
            r.fillPoly(
                    new float[] {bx + vw - 4, my2, bx + vw - 8, my2 + 3, bx + vw - 8, my2 - 3}, ac);
            r.drawSmoothCentered(
                    fit(r, v, vw - 22, 6.5f),
                    bx + vw / 2,
                    by + 3,
                    Fx.fade(Rx.WHITE, a),
                    6.5f,
                    true);
        } else if (e instanceof Link) {
            float ax = right - 2;
            int ac = Fx.fade(hv > 0.5f ? Rx.RED : Rx.MUTED, a);
            r.fillPoly(
                    new float[] {
                        ax - 4, cy - 4, ax, cy, ax - 4, cy + 4, ax - 6, cy + 4, ax - 2, cy, ax - 6,
                        cy - 4
                    },
                    ac);
        }
    }

    private float controlWidth(Renderer2D r, Entry e, float w) {
        if (e instanceof Toggle) {
            return 24;
        }
        if (e instanceof Slider) {
            return Math.min(120, w * 0.3f);
        }
        if (e instanceof Cycle) {
            return Math.max(
                    74, Math.min(110, r.smoothWidth(((Cycle) e).value.get(), 6.5f, true) + 26));
        }
        return 10;
    }

    private void drawPresets(
            Renderer2D r,
            Presets ps,
            float x,
            float y,
            float w,
            float h,
            float mx,
            float my,
            float a) {
        int n = ps.presets.size();
        float gap = 4;
        float cw = (w - gap * (n - 1)) / n;
        int cur = ps.current.getAsInt();
        for (int i = 0; i < n; i++) {
            Preset pr = ps.presets.get(i);
            float px = x + i * (cw + gap);
            boolean hov = mx >= px && mx < px + cw && my >= y && my < y + h && my >= top();
            boolean sel = i == cur;
            Rx.chamfer(
                    r,
                    px,
                    y,
                    cw,
                    h,
                    7,
                    Rx.TL | Rx.BR,
                    Fx.fade(sel ? 0xFF2A0F17 : hov ? Rx.CELL_HOVER : Rx.CELL, a));
            Rx.chamferStroke(
                    r,
                    px,
                    y,
                    cw,
                    h,
                    7,
                    Rx.TL | Rx.BR,
                    Fx.fade(sel ? Rx.RED : hov ? 0xFF4A4B55 : 0xFF202128, a));
            if (sel) {
                r.fillPoly(
                        new float[] {px, y + 7, px + 7, y, px + 10, y, px, y + 10},
                        Fx.fade(Rx.RED, a));
                Rx.slash(r, px + cw - 8, y + 8, 7, 1.6f, Fx.fade(Rx.RED, a));
            }
            r.drawSmooth(
                    pr.name.get().toUpperCase(Locale.ROOT),
                    px + 9,
                    y + 8,
                    Fx.fade(sel ? Rx.WHITE : 0xFFE0E1E6, a),
                    7,
                    true);
            int line = 0;
            for (String l : Rx.wrap(r, pr.desc.get(), cw - 16, 5.5f, false)) {
                if (line == 2) {
                    break;
                }
                r.drawSmooth(l, px + 9, y + 19 + line * 7, Fx.fade(0xFF8A8B96, a), 5.5f, false);
                line++;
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

    private Entry rowAt(float mx, float my) {
        if (mx < contentX() || mx > contentX() + contentW() || my < top() || my > bottom()) {
            return null;
        }
        for (Entry e : shown) {
            Float y = rowY.get(e);
            if (y != null && my >= y && my < y + e.height()) {
                return e;
            }
        }
        return null;
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        if (search.hovered(mx, my)) {
            super.mouseClicked(mx, my, button);
            return;
        }
        search.focus(false);
        for (int i = 0; i < cats.size(); i++) {
            float cy = catY(i);
            if (mx >= pad() && mx < pad() + SIDEBAR && my >= cy - 3 && my < cy + 11) {
                search.setText("");
                if (cat != i) {
                    cat = i;
                    lastCategory = i;
                }
                scroll = 0;
                scrollTarget = 0;
                changed = Fx.now();
                return;
            }
        }
        Entry e = rowAt(mx, my);
        if (e != null && button == 0) {
            if (e instanceof Toggle) {
                ((Toggle) e).flip.run();
            } else if (e instanceof Cycle) {
                ((Cycle) e).next.run();
            } else if (e instanceof Link) {
                source.save();
                ((Link) e).open.run();
            } else if (e instanceof Presets) {
                Presets ps = (Presets) e;
                int n = ps.presets.size();
                float cw = (contentW() - 4 * (n - 1)) / n;
                int i = (int) ((mx - contentX()) / (cw + 4));
                if (i >= 0 && i < n) {
                    ps.presets.get(i).apply.run();
                    Fx.toast(
                            t("gameSettings.presetApplied")
                                    .replace("{name}", ps.presets.get(i).name.get()));
                }
            } else if (e instanceof Slider) {
                float[] tr = track.get(e);
                if (tr != null) {
                    dragging = (Slider) e;
                    dragX = tr[0];
                    dragW = tr[1];
                    drag(mx);
                }
            }
            return;
        }
        super.mouseClicked(mx, my, button);
    }

    private void drag(float mx) {
        if (dragging != null && dragW > 0) {
            double f = Math.max(0, Math.min(1, (mx - dragX) / dragW));
            dragging.set.accept(f);
        }
    }

    @Override
    public void mouseDragged(float mx, float my, int button) {
        drag(mx);
    }

    @Override
    public void mouseReleased(float mx, float my, int button) {
        dragging = null;
    }

    @Override
    public void scrolled(float mx, float my, int amount) {
        scrollTarget -= Math.signum(amount) * 40;
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == KEY_ESCAPE) {
            if (searching()) {
                search.setText("");
                changed = Fx.now();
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
    }
}
