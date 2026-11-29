package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.ColorSetting;
import dev.rixsclient.common.setting.ModeSetting;
import dev.rixsclient.common.setting.NumberSetting;
import dev.rixsclient.render.Renderer2D;

/** Mira personalizada (estilo, tamanho, espessura, espaço, cor e contorno). */
public final class CrosshairModule extends Module {
    private final ModeSetting style =
            setting(new ModeSetting("style", "cross", "cross", "dot", "circle", "tshape"));
    private final NumberSetting size = setting(new NumberSetting("size", 5, 1, 15, 1, "px"));
    private final NumberSetting thickness =
            setting(new NumberSetting("thickness", 1, 1, 4, 1, "px"));
    private final NumberSetting gap = setting(new NumberSetting("gap", 2, 0, 8, 1, "px"));
    private final ColorSetting color = setting(new ColorSetting("color", 0xFFFFFFFF));
    private final BooleanSetting outline = setting(new BooleanSetting("outline", true));
    private final BooleanSetting centerDot = setting(new BooleanSetting("centerDot", false));

    public CrosshairModule(ModuleContext ctx) {
        super("crosshair", Category.VISUAL, "crosshair", false, false);
    }

    @Override
    protected void onSubscribe() {
        on(
                Events.RenderCrosshair.class,
                e -> {
                    e.cancel();
                    draw(e.renderer, e.width / 2f, e.height / 2f);
                });
    }

    private void bar(Renderer2D r, float x, float y, float w, float h, int c) {
        if (outline.on()) {
            r.fillRect(x - 1, y - 1, w + 2, h + 2, 0xC0000000);
        }
        r.fillRect(x, y, w, h, c);
    }

    void draw(Renderer2D r, float cx, float cy) {
        int c = color.argb(System.currentTimeMillis(), cx);
        float t = thickness.asInt();
        float s = size.asInt();
        float g = gap.asInt();
        float half = (float) Math.floor(t / 2);
        cx = (float) Math.floor(cx);
        cy = (float) Math.floor(cy);
        switch (style.get()) {
            case "dot":
                bar(r, cx - half, cy - half, t + 1, t + 1, c);
                return;
            case "circle":
                for (int i = 0; i < 24; i++) {
                    double a = Math.PI * 2 * i / 24;
                    bar(
                            r,
                            (float) Math.round(cx + Math.cos(a) * (s + g)),
                            (float) Math.round(cy + Math.sin(a) * (s + g)),
                            t,
                            t,
                            c);
                }
                break;
            case "tshape":
                bar(r, cx - half, cy + g, t, s, c);
                bar(r, cx - g - s, cy - half, s, t, c);
                bar(r, cx + g + 1, cy - half, s, t, c);
                break;
            default:
                bar(r, cx - half, cy - g - s, t, s, c);
                bar(r, cx - half, cy + g + 1, t, s, c);
                bar(r, cx - g - s, cy - half, s, t, c);
                bar(r, cx + g + 1, cy - half, s, t, c);
        }
        if (centerDot.on()) {
            bar(r, cx - half, cy - half, t, t, c);
        }
    }
}
