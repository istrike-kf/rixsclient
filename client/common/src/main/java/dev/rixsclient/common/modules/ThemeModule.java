package dev.rixsclient.common.modules;

import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;

/**
 * Visual do Rixs nas telas do Minecraft (fundo cinematográfico, botões e telas de carregamento).
 */
public final class ThemeModule extends Module {
    private final BooleanSetting backgrounds = setting(new BooleanSetting("backgrounds", true));
    private final BooleanSetting buttons = setting(new BooleanSetting("buttons", true));
    private final BooleanSetting embers = setting(new BooleanSetting("embers", true));

    public ThemeModule() {
        super("theme", Category.VISUAL, "sparkles", true, false);
    }

    public boolean backgrounds() {
        return isEnabled() && backgrounds.on();
    }

    public boolean buttons() {
        return isEnabled() && buttons.on();
    }

    /** Brasas e luzes animadas no fundo (desligar ajuda PC fraco). */
    public boolean embers() {
        return embers.on();
    }
}
