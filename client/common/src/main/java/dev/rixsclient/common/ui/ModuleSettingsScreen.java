package dev.rixsclient.common.ui;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.ColorSetting;
import dev.rixsclient.common.setting.KeybindSetting;
import dev.rixsclient.common.setting.ModeSetting;
import dev.rixsclient.common.setting.NumberSetting;
import dev.rixsclient.common.setting.Setting;
import dev.rixsclient.render.Renderer2D;

/** Configurações de um módulo, com prévia ao vivo (o HUD continua desenhado por trás). */
public final class ModuleSettingsScreen extends UiScreen {
    private static final int[] PALETTE = {
        0xFFFFFFFF,
        0xFFFF2E4D,
        0xFFFF5533,
        0xFFFFB020,
        0xFF3DDC84,
        0xFF33A1FF,
        0xFFB45CFF,
        0xFF000000,
        0x80000000
    };
    private final RixsCore core;
    private final Module module;
    private final UiScreen back;
    private KeybindSetting waitingKey;
    private float panelX;
    private float panelY;
    private float panelW;
    private float panelH;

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

    @Override
    protected void layout() {
        panelW = Math.min(width - 20, 240);
        panelH = Math.min(height - 20, 280);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        float x = panelX + 10;
        float w = panelW - 20;
        float y = panelY + 36;
        widgets.add(
                new Toggle(t("menu.enabled"), module::isEnabled, module::toggle)
                        .bounds(x, y, w, 14));
        y += 20;
        for (Setting<?> s : module.settings()) {
            if (!s.isVisible() || y > panelY + panelH - 50) {
                continue;
            }
            if (s instanceof BooleanSetting) {
                BooleanSetting b = (BooleanSetting) s;
                widgets.add(
                        new Toggle(
                                        name(s),
                                        b::on,
                                        () -> {
                                            b.toggle();
                                            relayout();
                                        })
                                .bounds(x, y, w, 14));
                y += 18;
            } else if (s instanceof NumberSetting) {
                widgets.add(new Slider(name(s), (NumberSetting) s).bounds(x, y, w, 20));
                y += 24;
            } else if (s instanceof ModeSetting) {
                ModeSetting m = (ModeSetting) s;
                widgets.add(
                        new Button(() -> name(s) + ": " + t("mode." + m.get()), false, m::cycle)
                                .bounds(x, y, w, 16));
                y += 20;
            } else if (s instanceof ColorSetting) {
                ColorSetting c = (ColorSetting) s;
                widgets.add(new ColorButton(name(s), c).bounds(x, y, w, 16));
                y += 20;
            } else if (s instanceof KeybindSetting) {
                KeybindSetting k = (KeybindSetting) s;
                widgets.add(
                        new Button(
                                        () ->
                                                name(s)
                                                        + ": "
                                                        + (waitingKey == k
                                                                ? t("menu.pressKey")
                                                                : k.isBound()
                                                                        ? core.game()
                                                                                .keyLabel(k.get())
                                                                        : t("menu.noKey")),
                                        false,
                                        () -> waitingKey = k)
                                .bounds(x, y, w, 16));
                y += 20;
            }
        }
        float by = panelY + panelH - 24;
        widgets.add(
                new Button(
                                () -> t("menu.reset"),
                                false,
                                () -> {
                                    for (Setting<?> s : module.settings()) {
                                        s.reset();
                                    }
                                    relayout();
                                })
                        .bounds(panelX + 10, by, 70, 16));
        widgets.add(
                new Button(() -> t("menu.back"), true, () -> host.open(back))
                        .bounds(panelX + panelW - 70, by, 60, 16));
    }

    private void relayout() {
        attach(host, width, height);
    }

    /** Escolhe a cor numa paleta; botão direito liga o arco-íris (chroma). */
    private final class ColorButton extends Widget {
        private final String label;
        private final ColorSetting color;

        ColorButton(String label, ColorSetting color) {
            this.label = label;
            this.color = color;
        }

        @Override
        public void render(Renderer2D r, float mx, float my) {
            r.drawText(label, x, y + 4, Theme.TEXT, false);
            int c = color.argb(System.currentTimeMillis(), x);
            r.fillRoundedRect(x + w - 30, y + 1, 30, h - 2, 3, 0xFF000000 | 0x333333);
            r.fillRoundedRect(x + w - 29, y + 2, 28, h - 4, 3, c);
            if (color.chroma()) {
                r.drawText("RGB", x + w - 56, y + 4, Theme.MUTED, false);
            }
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

    @Override
    public void render(Renderer2D r, float mx, float my) {
        r.fillRect(0, 0, width, height, 0x66000000);
        r.fillRoundedRect(panelX, panelY, panelW, panelH, 6, Theme.BG);
        r.drawText(t(module.nameKey()), panelX + 10, panelY + 8, Theme.TEXT, false);
        r.drawText(fitDesc(r), panelX + 10, panelY + 20, Theme.MUTED, false);
        super.render(r, mx, my);
    }

    private String fitDesc(Renderer2D r) {
        String d = t(module.descriptionKey());
        while (r.textWidth(d) > panelW - 20 && d.length() > 3) {
            d = d.substring(0, d.length() - 2);
        }
        return d;
    }

    @Override
    public void keyTyped(char c, int key) {
        if (waitingKey != null) {
            waitingKey.set(key == KEY_ESCAPE ? KeybindSetting.NONE : key);
            waitingKey = null;
            return;
        }
        if (key == KEY_ESCAPE) {
            host.open(back);
            return;
        }
        super.keyTyped(c, key);
    }

    @Override
    public void onClose() {
        core.save();
    }
}
