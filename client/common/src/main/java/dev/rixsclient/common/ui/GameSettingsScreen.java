package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.render.Renderer2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Configurações do Minecraft (e do OptiFine) com a cara da Rixs: categorias numa barra lateral e
 * cada opção numa linha com interruptor, slider, seletor ou atalho para a tela completa. As opções
 * vêm do adaptador da versão.
 */
public final class GameSettingsScreen extends UiScreen {
    /** Uma linha de opção. */
    public abstract static class Entry {
        final Supplier<String> label;

        Entry(Supplier<String> label) {
            this.label = label;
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

    /** Escolha entre valores (clique avança, botão direito volta). */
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

        /** Sem nenhuma opção (ex.: categoria só do OptiFine sem ele). */
        public boolean isEmptyForAdapter() {
            return entries.isEmpty();
        }
    }

    /** O que só o adaptador do jogo sabe fazer. */
    public interface Source {
        List<Category> categories();

        boolean inWorld();

        /** Grava as opções no disco. */
        void save();

        /** Voltar para a tela de onde veio. */
        void back();
    }

    private static final float SIDEBAR = 112;
    private static final float ROW = 22;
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
    private final java.util.Map<Entry, float[]> anim = new java.util.HashMap<>();
    private final java.util.Map<Entry, float[]> track = new java.util.HashMap<>();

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
        return pad() + SIDEBAR + 14;
    }

    private float contentW() {
        return width - contentX() - pad();
    }

    private float top() {
        return pad() + 46;
    }

    private float bottom() {
        return height - pad() - 24;
    }

    private float catY(int i) {
        return top() + 4 + i * 17;
    }

    @Override
    protected void layout() {
        opened = Fx.now();
        cats = source.categories();
        cat = Math.min(lastCategory, cats.size() - 1);
        widgets.add(
                new Button(() -> t("menu.done"), true, this::done)
                        .bounds(width - pad() - 96, height - pad() - 16, 96, 16));
    }

    private void done() {
        source.save();
        source.back();
    }

    private float maxScroll() {
        return Math.max(0, cats.get(cat).entries.size() * ROW - (bottom() - top()));
    }

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 320));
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

        // Barra lateral.
        float sx = pad();
        Rx.chamfer(
                r, sx, top(), SIDEBAR, bottom() - top(), 8, Rx.TL | Rx.BR, Fx.fade(0xC00E0F14, p));
        Rx.chamferStroke(
                r, sx, top(), SIDEBAR, bottom() - top(), 8, Rx.TL | Rx.BR, Fx.fade(Rx.LINE, p));
        float target = catY(cat);
        catSlide = catSlide < 0 ? target : Fx.approach(catSlide, target, dt, 18);
        Rx.slantedH(r, sx + 4, catSlide - 3, SIDEBAR - 8, 15, Fx.fade(0x55FF2E4D, p), 0);
        Rx.slanted(r, sx + 4, catSlide - 3, 3, 15, Fx.fade(Rx.RED, p));
        for (int i = 0; i < cats.size(); i++) {
            Category c = cats.get(i);
            float cy = catY(i);
            boolean hov = mx >= sx && mx < sx + SIDEBAR && my >= cy - 3 && my < cy + 12;
            int col = i == cat ? Rx.WHITE : hov ? 0xFFD8D9E0 : Rx.MUTED;
            r.drawImage("ui/" + c.icon, sx + 13, cy + 0.5f, 8, 8, Fx.fade(col, p));
            r.drawSmooth(c.title, sx + 26, cy - 0.5f, Fx.fade(col, p), 7.5f, i == cat);
        }

        // Opções da categoria.
        Category c = cats.get(cat);
        float cx = contentX();
        float cw = contentW();
        String title = c.title.toUpperCase(Locale.ROOT);
        Fx.drawSpaced(r, title, cx, top() - 14, Fx.fade(Rx.WHITE, p), 8, 2);
        r.fillRect(cx, top() - 3, cw, 1, Fx.fade(Rx.LINE, p));
        Rx.slanted(r, cx, top() - 3.5f, 36, 2, Fx.fade(Rx.RED, p));
        r.scissor(cx - 2, top() + 2, cw + 4, bottom() - top() - 2);
        long start = Math.max(opened, changed);
        for (int i = 0; i < c.entries.size(); i++) {
            Entry e = c.entries.get(i);
            float y = top() + 4 + i * ROW - scroll;
            if (y + ROW < top() || y > bottom()) {
                continue;
            }
            float appear = Fx.easeOutCubic(Fx.progress(start, Math.min(i, 12) * 22L, 300));
            r.push();
            r.translate((1 - appear) * 8, 0);
            drawRow(r, e, cx, y, cw, ROW - 3, mx, my, dt, appear * p);
            r.pop();
        }
        r.endScissor();
        float max = maxScroll();
        if (max > 0) {
            float track = bottom() - top();
            float bar = Math.max(20, track * track / (track + max));
            float by = top() + (track - bar) * (scroll / max);
            r.fillRect(width - pad() + 4, by, 2, bar, Rx.RED);
        }
        super.render(r, mx, my);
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
        r.drawSmooth(
                e.label.get(), x + 10, y + (h - 7) / 2 - 0.5f, Fx.fade(0xFFE6E7EC, a), 7, false);
        float right = x + w - 8;
        if (e instanceof Toggle) {
            Toggle tg = (Toggle) e;
            an[1] = Fx.approach(an[1], tg.on.getAsBoolean() ? 1 : 0, dt, 18);
            Rx.toggle(r, right - 24, y + (h - 10) / 2, 24, 10, Fx.easeOutCubic(an[1]), a);
        } else if (e instanceof Slider) {
            Slider s = (Slider) e;
            String v = s.value.get();
            float vw = r.smoothWidth(v, 6.5f, true);
            float sw = Math.min(110, w * 0.4f);
            float sx = right - sw - vw - 8;
            float sy = y + h / 2;
            track.put(e, new float[] {sx, sw});
            r.fillRect(sx, sy - 0.5f, sw, 2, Fx.fade(0xFF26272F, a));
            float f = (float) Math.max(0, Math.min(1, s.fraction.getAsDouble()));
            r.fillGradientH(sx, sy - 0.5f, sw * f, 2, Fx.fade(Rx.RED_DEEP, a), Fx.fade(Rx.RED, a));
            Rx.slanted(r, sx + sw * f - 4.5f, sy - 5, 9, 10, Fx.fade(0xFFF4F5F8, a));
            r.drawSmooth(
                    v, right - vw, y + (h - 6.5f) / 2 - 0.5f, Fx.fade(Rx.WHITE, a), 6.5f, true);
        } else if (e instanceof Cycle) {
            Cycle cy = (Cycle) e;
            String v = cy.value.get();
            float vw = Math.max(70, r.smoothWidth(v, 6.5f, true) + 26);
            float bx = right - vw;
            float by = y + (h - 13) / 2;
            boolean ch = hov && mx >= bx;
            Rx.chamfer(
                    r, bx, by, vw, 13, 4, Rx.TL | Rx.BR, Fx.fade(ch ? 0xFF2A2B33 : 0xFF1C1D24, a));
            Rx.chamferStroke(
                    r, bx, by, vw, 13, 4, Rx.TL | Rx.BR, Fx.fade(ch ? Rx.RED : Rx.LINE, a));
            int ac = Fx.fade(ch ? Rx.RED : Rx.MUTED, a);
            float my2 = by + 6.5f;
            r.fillPoly(new float[] {bx + 4, my2, bx + 8, my2 - 3, bx + 8, my2 + 3}, ac);
            r.fillPoly(
                    new float[] {bx + vw - 4, my2, bx + vw - 8, my2 + 3, bx + vw - 8, my2 - 3}, ac);
            r.drawSmoothCentered(v, bx + vw / 2, by + 3, Fx.fade(Rx.WHITE, a), 6.5f, true);
        } else if (e instanceof Link) {
            float ax = right - 6;
            float ay = y + h / 2;
            int ac = Fx.fade(hv > 0.5f ? Rx.RED : Rx.MUTED, a);
            r.fillPoly(
                    new float[] {
                        ax - 4, ay - 4, ax, ay, ax - 4, ay + 4, ax - 6, ay + 4, ax - 2, ay, ax - 6,
                        ay - 4
                    },
                    ac);
        }
    }

    /** Linha sob o mouse (índice na categoria) ou -1. */
    private int rowAt(float mx, float my) {
        if (mx < contentX() || mx > contentX() + contentW() || my < top() || my > bottom()) {
            return -1;
        }
        int i = (int) ((my - top() - 4 + scroll) / ROW);
        float y = top() + 4 + i * ROW - scroll;
        if (i < 0 || i >= cats.get(cat).entries.size() || my > y + ROW - 3) {
            return -1;
        }
        return i;
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        for (int i = 0; i < cats.size(); i++) {
            float cy = catY(i);
            if (mx >= pad() && mx < pad() + SIDEBAR && my >= cy - 3 && my < cy + 12) {
                if (cat != i) {
                    cat = i;
                    lastCategory = i;
                    scroll = 0;
                    scrollTarget = 0;
                    changed = Fx.now();
                }
                return;
            }
        }
        int i = rowAt(mx, my);
        if (i >= 0) {
            Entry e = cats.get(cat).entries.get(i);
            if (e instanceof Toggle) {
                ((Toggle) e).flip.run();
            } else if (e instanceof Cycle) {
                ((Cycle) e).next.run();
            } else if (e instanceof Link) {
                source.save();
                ((Link) e).open.run();
            } else if (e instanceof Slider) {
                float[] tr = track.get(e);
                if (tr != null) {
                    dragging = (Slider) e;
                    dragX = tr[0];
                    dragW = tr[1];
                }
                drag(mx);
            }
            return;
        }
        super.mouseClicked(mx, my, button);
    }

    private void drag(float mx) {
        if (dragging != null) {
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
        scrollTarget -= Math.signum(amount) * ROW * 2;
    }

    @Override
    public void keyTyped(char c, int key) {
        if (key == KEY_ESCAPE) {
            done();
        }
    }

    @Override
    public void onClose() {
        source.save();
    }
}
