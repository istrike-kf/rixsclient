package dev.rixsclient.common.modules;

import dev.rixsclient.common.hud.HudStyle;
import dev.rixsclient.common.i18n.Lang;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** O que os módulos recebem do núcleo: traduções, estilo do HUD e relógio. */
public final class ModuleContext {
    public final Supplier<Lang> lang;
    public final Supplier<HudStyle> style;
    public final LongSupplier clock;

    public ModuleContext(Supplier<Lang> lang, Supplier<HudStyle> style, LongSupplier clock) {
        this.lang = lang;
        this.style = style;
        this.clock = clock;
    }

    public String t(String key, Object... args) {
        return lang.get().t(key, args);
    }
}
