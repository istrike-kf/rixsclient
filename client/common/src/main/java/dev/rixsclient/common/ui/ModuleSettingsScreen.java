package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.ColorSetting;
import dev.rixsclient.common.setting.KeybindSetting;
import dev.rixsclient.common.setting.ModeSetting;
import dev.rixsclient.common.setting.NumberSetting;
import dev.rixsclient.common.setting.Setting;
import dev.rixsclient.common.setting.TextSetting;
import dev.rixsclient.render.Renderer2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Configurações de um módulo: cabeçalho com ícone, cada opção numa linha (interruptor, slider,
 * seletor, cor, tecla ou texto) e rolagem suave. O HUD continua desenhado atrás (prévia ao vivo).
 */
public final class ModuleSettingsScreen extends UiScreen {
    private static final int[] PALETTE = {
        0xFFFFFFFF,
        0xFFFF2D55,
        0xFFFF8A3D,
        0xFFFFD60A,
        0xFF3DDC84,
        0xFF33A1FF,
        0xFFB45CFF,
        0xFFFF6FB5,
        0xFF000000,
        0x80000000
    };
    private static final float ROW = 24;
    private final RixsCore core;
    private final Module module;
    private final UiScreen back;
    private final List<Widget> rows = new ArrayList<>();
    private final List<Widget> footer = new ArrayList<>();
    private KeybindSetting waitingKey;
    private float px;
    private float py;
    private float pw;
    private float ph;
    private float scroll;
    private float scrollTarget;
    private float contentH;
    private long opened;
    private long last = Fx.now();

    public ModuleSettingsScreen(RixsCore core, Module module, UiScreen back) {
        this.core = core;
        this.module = module;
        this.back = back;
    }

    private String t(String key, Object... args) {
        return core.lang().t(key, args);
    }

    private String name(Setting<?> s) {
        return t(s.nameKey(module.id()));
    }

    private float listTop() {
        return py + 52;
    }

    private float listBottom() {
        return py + ph - 30;
    }

    @Override
    protected void layout() {
        if (opened == 0) {
            opened = Fx.now();
        }
        pw = Math.min(width - 16, 300);
        ph = Math.min(height - 16, 300);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        rows.clear();
        footer.clear();
        float x = px + 12;
        float w = pw - 24;
        float y = 0;
        rows.add(
                new Row(t("menu.enabled"), new SwitchControl(module::isEnabled, module::toggle))
                        .at(x, y, w));
        y += ROW;
        for (Setting<?> s : module.settings()) {
            if (!s.isVisible()) {
                continue;
            }
            Widget control;
            if (s instanceof BooleanSetting) {
                BooleanSetting b = (BooleanSetting) s;
                control =
                        new SwitchControl(
                                b::on,
                                () -> {
                                    b.toggle();
                                    relayout();
                                });
            } else if (s instanceof NumberSetting) {
                control = new SliderControl((NumberSetting) s);
            } else if (s instanceof ModeSetting) {
                control = new ModeControl((ModeSetting) s);
            } else if (s instanceof ColorSetting) {
                control = new ColorControl((ColorSetting) s);
            } else if (s instanceof KeybindSetting) {
                control = new KeyControl((KeybindSetting) s);
            } else if (s instanceof TextSetting) {
                TextSetting ts = (TextSetting) s;
                TextField f = new TextField("", ts.maxLength(), ts::set);
                f.setText(ts.get());
                control = f;
            } else {
                continue;
            }
            rows.add(new Row(name(s), control).at(x, y, w));
            y += ROW;
        }
        contentH = y;
        float by = py + ph - 24;
        footer.add(
                new Button(
                                () -> t("menu.reset"),
                                false,
                                () -> {
                                    for (Setting<?> s : module.settings()) {
                                        s.reset();
                                    }
                                    relayout();
                                })
                        .bounds(px + 12, by, 80, 16));
        footer.add(
                new Button(() -> t("menu.back"), true, () -> host.open(back))
                        .bounds(px + pw - 92, by, 80, 16));
        positionRows();
    }

    private void relayout() {
        float keep = scrollTarget;
        attach(host, width, height);
        scrollTarget = keep;
        scroll = keep;
        positionRows();
    }

    private void positionRows() {
        for (Widget wd : rows) {
            Row r = (Row) wd;
            r.place(listTop() + r.baseY - scroll);
        }
    }

    // ---------------------------------------------------------------- linha

    /** Uma opção: rótulo à esquerda, controle à direita, num card. */
    private final class Row extends Widget {
        final String label;
        final Widget control;
        float baseY;

        Row(String label, Widget control) {
            this.label = label;
            this.control = control;
        }

        Row at(float x, float y, float w) {
            this.baseY = y;
            bounds(x, y, w, ROW - 4);
            return this;
        }

        void place(float yy) {
            this.y = yy;
            float cw =
                    control instanceof SliderControl || control instanceof TextField
                            ? w * 0.48f
                            : 70;
            if (control instanceof SwitchControl) {
                cw = 26;
            }
            control.bounds(x + w - cw - 8, yy + (h - 12) / 2f, cw, 12);
            if (control instanceof TextField) {
                control.bounds(x + w - cw - 6, yy + 2, cw, h - 4);
            }
        }

        @Override
        public void render(Renderer2D r, float mx, float my) {
            boolean hov = hovered(mx, my);
            r.drawNineSlice(
                    hov ? "ui/sprites/card_hover" : "ui/sprites/card",
                    x,
                    y,
                    w,
                    h,
                    24,
                    6,
                    0xFFFFFFFF);
            r.drawSmooth(label, x + 9, y + (h - 7.5f) / 2f - 0.5f, 0xFFE6E6EC, 7.5f, false);
            control.render(r, mx, my);
        }

        @Override
        public boolean mouseClicked(float mx, float my, int button) {
            return control.mouseClicked(mx, my, button);
        }

        @Override
        public void mouseDragged(float mx, float my, int button) {
            control.mouseDragged(mx, my, button);
        }

        @Override
        public void mouseReleased(float mx, float my, int button) {
            control.mouseReleased(mx, my, button);
        }

        @Override
        public boolean keyTyped(char c, int key) {
            return control.keyTyped(c, key);
        }
    }

    // ---------------------------------------------------------------- controles

    private static final class SwitchControl extends Widget {
        private final java.util.function.BooleanSupplier value;
        private final Runnable flip;
        private float k = -1;
        private long last = Fx.now();

        SwitchControl(java.util.function.BooleanSupplier value, Runnable flip) {
            this.value = value;
            this.flip = flip;
        }

        @Override
        public void render(Renderer2D r, float mx, float my) {
            long now = Fx.now();
            boolean on = value.getAsBoolean();
            k = k < 0 ? (on ? 1 : 0) : Fx.approach(k, on ? 1 : 0, now - last, 18);
            last = now;
            r.drawImage("ui/sprites/bl_switch_off", x, y, w, h, Fx.fade(0xFFFFFFFF, 1 - k));
            r.drawImage("ui/sprites/bl_switch_on", x, y, w, h, Fx.fade(0xFFFFFFFF, k));
        }

        @Override
        public boolean mouseClicked(float mx, float my, int button) {
            if (button == 0 && mx >= x - 4 && mx < x + w + 4 && my >= y - 4 && my < y + h + 4) {
                flip.run();
                return true;
            }
            return false;
        }
    }

    private static final class SliderControl extends Widget {
        private final NumberSetting s;
        private boolean dragging;

        SliderControl(NumberSetting s) {
            this.s = s;
        }

        private String value() {
            double v = s.get();
            String n =
                    s.step() >= 1
                            ? String.valueOf(Math.round(v))
                            : String.format(java.util.Locale.ROOT, "%.2f", v);
            return n + s.unit();
        }

        @Override
        public void render(Renderer2D r, float mx, float my) {
            String v = value();
            float vw = r.smoothWidth(v, 6.5f, true);
            float tw = w - vw - 6;
            float ty = y + h / 2f - 2.5f;
            r.drawNineSlice("ui/sprites/track", x, ty, tw, 5, 12, 2.5f, 0xFFFFFFFF);
            float fw = (float) (tw * s.fraction());
            if (fw > 1) {
                r.drawNineSlice(
                        "ui/sprites/track_fill", x, ty, Math.max(5, fw), 5, 12, 2.5f, 0xFFFFFFFF);
            }
            r.drawImage("ui/sprites/knob", x + fw - 4.5f, y + h / 2f - 5, 9, 10);
            r.drawSmooth(v, x + w - vw, y + h / 2f - 4, 0xFFFFFFFF, 6.5f, true);
        }

        private void update(float mx) {
            String v = value();
            float tw = w - 30;
            s.setFraction((mx - x) / tw);
        }

        @Override
        public boolean mouseClicked(float mx, float my, int button) {
            if (button == 0 && mx >= x - 3 && mx < x + w && my >= y - 4 && my < y + h + 4) {
                dragging = true;
                update(mx);
                return true;
            }
            return false;
        }

        @Override
        public void mouseDragged(float mx, float my, int button) {
            if (dragging) {
                update(mx);
            }
        }

        @Override
        public void mouseReleased(float mx, float my, int button) {
            dragging = false;
        }
    }

    private final class ModeControl extends Widget {
        private final ModeSetting m;

        ModeControl(ModeSetting m) {
            this.m = m;
        }

        @Override
        public void render(Renderer2D r, float mx, float my) {
            boolean hov = hovered(mx, my);
            r.drawNineSlice(
                    hov ? "ui/sprites/chip_hover" : "ui/sprites/chip",
                    x,
                    y - 1,
                    w,
                    h + 2,
                    22,
                    6,
                    0xFFFFFFFF);
            r.drawImage("ui/sprites/arrow_left", x + 2, y + 1.5f, 9, 9, 0xFFBFBFC8);
            r.drawImage("ui/sprites/arrow_right", x + w - 11, y + 1.5f, 9, 9, 0xFFBFBFC8);
            String v = t("mode." + m.get());
            String shown = v;
            while (r.smoothWidth(shown, 6.5f, true) > w - 24 && shown.length() > 2) {
                shown = shown.substring(0, shown.length() - 1);
            }
            r.drawSmoothCentered(shown, x + w / 2, y + 2.5f, 0xFFFFFFFF, 6.5f, true);
        }

        @Override
        public boolean mouseClicked(float mx, float my, int button) {
            if (!hovered(mx, my)) {
                return false;
            }
            if (button == 1 || mx < x + 14) {
                // Para trás.
                List<String> modes = m.modes();
                int i = modes.indexOf(m.get());
                m.set(modes.get((i - 1 + modes.size()) % modes.size()));
            } else {
                m.cycle();
            }
            return true;
        }
    }

    private static final class ColorControl extends Widget {
        private final ColorSetting color;

        ColorControl(ColorSetting color) {
            this.color = color;
        }

        @Override
        public void render(Renderer2D r, float mx, float my) {
            int c = color.argb(System.currentTimeMillis(), x);
            r.fillRoundedRect(x + w - 26, y - 1, 26, h + 2, 4, 0xFF2A2630);
            r.fillRoundedRect(x + w - 25, y, 24, h, 3, c);
            r.drawSmooth(
                    color.chroma() ? "RGB" : "", x + w - 48, y + 2.5f, Theme.ACCENT, 6.5f, true);
        }

        @Override
        public boolean mouseClicked(float mx, float my, int button) {
            if (!hovered(mx, my)) {
                return false;
            }
            if (button == 1) {
                color.setChroma(!color.chroma());
                return true;
            }
            int i = 0;
            for (int k = 0; k < PALETTE.length; k++) {
                if (PALETTE[k] == color.get()) {
                    i = k + 1;
                }
            }
            color.set(PALETTE[i % PALETTE.length]);
            return true;
        }
    }

    private final class KeyControl extends Widget {
        private final KeybindSetting k;

        KeyControl(KeybindSetting k) {
            this.k = k;
        }

        @Override
        public void render(Renderer2D r, float mx, float my) {
            boolean waiting = waitingKey == k;
            String label =
                    waiting
                            ? t("menu.pressKey")
                            : k.isBound() ? core.game().keyLabel(k.get()) : t("menu.noKey");
            r.drawNineSlice(
                    waiting || hovered(mx, my) ? "ui/sprites/chip_hover" : "ui/sprites/chip",
                    x,
                    y - 1,
                    w,
                    h + 2,
                    22,
                    6,
                    0xFFFFFFFF);
            r.drawSmoothCentered(
                    label, x + w / 2, y + 2.5f, waiting ? Theme.ACCENT : 0xFFFFFFFF, 6.5f, true);
        }

        @Override
        public boolean mouseClicked(float mx, float my, int button) {
            if (button == 0 && hovered(mx, my)) {
                waitingKey = k;
                return true;
            }
            return false;
        }
    }

    // ---------------------------------------------------------------- tela

    @Override
    public void render(Renderer2D r, float mx, float my) {
        long now = Fx.now();
        float dt = now - last;
        last = now;
        float max = Math.max(0, contentH - (listBottom() - listTop()));
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        float before = scroll;
        scroll = Fx.approach(scroll, scrollTarget, dt, 16);
        if (Math.abs(before - scroll) > 0.01f) {
            positionRows();
        }
        float p = Fx.easeOutCubic(Fx.progress(opened, 0, 280));
        r.fillRect(0, 0, width, height, Fx.fade(0x77000000, p));
        r.push();
        r.translate(0, (1 - p) * 8);
        r.drawGlow(px + pw / 2, py + ph / 2, pw * 0.7f, Fx.fade(0x22FF2D55, p));
        r.drawNineSlice("ui/sprites/panel", px, py, pw, ph, 30, 12, Fx.fade(0xFFFFFFFF, p));
        // Cabeçalho.
        r.drawImage("ui/sprites/tab_on", px + 12, py + 10, 22, 22);
        r.drawImage(ModMenuScreen.icon(module.id()), px + 17, py + 15, 12, 12, 0xFFFFFFFF);
        r.drawSmooth(t(module.nameKey()), px + 40, py + 10, 0xFFFFFFFF, 12, true);
        String desc = t(module.descriptionKey());
        String line = desc;
        while (r.smoothWidth(line, 6.5f, false) > pw - 52 && line.length() > 3) {
            line = line.substring(0, line.length() - 2);
        }
        if (!line.equals(desc)) {
            line = line + "…";
        }
        r.drawSmooth(line, px + 40, py + 25, 0xFF8A8A95, 6.5f, false);
        r.drawImage("ui/sprites/glow_line", px + 12, py + 40, pw - 24, 2);
        // Linhas.
        r.scissor(px + 6, listTop() - 2, pw - 12, listBottom() - listTop() + 4);
        for (Widget wd : rows) {
            if (wd.y + wd.h >= listTop() - 4 && wd.y <= listBottom() + 4) {
                wd.render(r, mx, my);
            }
        }
        r.endScissor();
        if (max > 0) {
            float track = listBottom() - listTop();
            float bar = Math.max(20, track * track / (track + max));
            float by = listTop() + (track - bar) * (scroll / max);
            r.fillRoundedRect(px + pw - 6, by, 2, bar, 1, 0x40FFFFFF);
        }
        for (Widget wd : footer) {
            wd.render(r, mx, my);
        }
        r.pop();
    }

    @Override
    public void mouseClicked(float mx, float my, int button) {
        for (Widget wd : new ArrayList<>(footer)) {
            if (wd.mouseClicked(mx, my, button)) {
                return;
            }
        }
        if (my < listTop() || my > listBottom()) {
            return;
        }
        for (Widget wd : rows) {
            Row row = (Row) wd;
            if (row.control instanceof TextField) {
                ((TextField) row.control).focus(false);
            }
        }
        for (Widget wd : new ArrayList<>(rows)) {
            if (wd.mouseClicked(mx, my, button)) {
                return;
            }
        }
    }

    @Override
    public void mouseDragged(float mx, float my, int button) {
        for (Widget wd : rows) {
            wd.mouseDragged(mx, my, button);
        }
    }

    @Override
    public void mouseReleased(float mx, float my, int button) {
        for (Widget wd : rows) {
            wd.mouseReleased(mx, my, button);
        }
    }

    @Override
    public void scrolled(float mx, float my, int amount) {
        scrollTarget -= Math.signum(amount) * ROW * 2;
    }

    @Override
    public void keyTyped(char c, int key) {
        if (waitingKey != null) {
            waitingKey.set(key == KEY_ESCAPE ? KeybindSetting.NONE : key);
            waitingKey = null;
            return;
        }
        for (Widget wd : rows) {
            Row row = (Row) wd;
            if (row.control instanceof TextField && ((TextField) row.control).focused()) {
                if (key == KEY_ESCAPE) {
                    ((TextField) row.control).focus(false);
                    return;
                }
                row.control.keyTyped(c, key);
                return;
            }
        }
        if (key == KEY_ESCAPE) {
            host.open(back);
        }
    }

    @Override
    public void onClose() {
        core.save();
    }
}
