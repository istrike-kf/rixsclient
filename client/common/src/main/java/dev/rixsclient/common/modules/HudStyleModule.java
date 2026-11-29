package dev.rixsclient.common.modules;

import dev.rixsclient.common.hud.HudStyle;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.ColorSetting;

/** Estilo global dos textos do HUD. Os outros módulos de texto leem daqui. */
public final class HudStyleModule extends Module implements HudStyle {
    private final ColorSetting text = setting(new ColorSetting("textColor", 0xFFFFFFFF));
    private final BooleanSetting background = setting(new BooleanSetting("background", true));
    private final ColorSetting backgroundColor =
            setting(new ColorSetting("backgroundColor", 0x80000000));
    private final BooleanSetting shadow = setting(new BooleanSetting("shadow", true));
    private final BooleanSetting rounded = setting(new BooleanSetting("rounded", true));

    public HudStyleModule() {
        super("hudstyle", Category.HUD, "palette", true, false);
        backgroundColor.visibleWhen(background::on);
    }

    @Override
    public int textColor(long timeMillis, float x) {
        return text.argb(timeMillis, x);
    }

    @Override
    public boolean background() {
        return background.on();
    }

    @Override
    public int backgroundColor() {
        return backgroundColor.get();
    }

    @Override
    public boolean shadow() {
        return shadow.on();
    }

    @Override
    public boolean rounded() {
        return rounded.on();
    }
}
