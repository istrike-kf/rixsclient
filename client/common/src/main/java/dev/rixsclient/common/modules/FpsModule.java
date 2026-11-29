package dev.rixsclient.common.modules;

import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.hud.TextHudElement;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import java.util.Collections;

public final class FpsModule extends Module {
    public FpsModule(ModuleContext ctx) {
        super("fps", Category.HUD, "gauge", true, false);
        hud(
                new TextHudElement(
                        "fps",
                        new HudPosition(Anchor.TOP_LEFT, 4, 4, 1),
                        ctx.style,
                        () -> Collections.singletonList(game.fps() + " FPS"),
                        () -> Collections.singletonList("144 FPS"),
                        () -> true));
    }
}
