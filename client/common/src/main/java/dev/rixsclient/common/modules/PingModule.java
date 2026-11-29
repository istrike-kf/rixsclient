package dev.rixsclient.common.modules;

import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.hud.TextHudElement;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import java.util.Collections;

/** Ping até o servidor (some no singleplayer). */
public final class PingModule extends Module {
    public PingModule(ModuleContext ctx) {
        super("ping", Category.HUD, "signal", true, false);
        hud(
                new TextHudElement(
                        "ping",
                        new HudPosition(Anchor.TOP_LEFT, 4, 40, 1),
                        ctx.style,
                        () ->
                                game.ping() < 0
                                        ? Collections.emptyList()
                                        : Collections.singletonList(
                                                color(game.ping()) + game.ping() + " ms"),
                        () -> Collections.singletonList(color(42) + "42 ms"),
                        () -> game.ping() >= 0));
    }

    /** Código de cor do Minecraft pela faixa de ping. */
    static String color(int ping) {
        return ping < 80 ? "§a" : ping < 150 ? "§e" : "§c";
    }
}
