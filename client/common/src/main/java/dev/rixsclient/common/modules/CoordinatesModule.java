package dev.rixsclient.common.modules;

import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.hud.TextHudElement;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** XYZ, direção e bioma. Sensível para servidores (pode ser desligado pelas regras). */
public final class CoordinatesModule extends Module {
    private final BooleanSetting showBiome = setting(new BooleanSetting("showBiome", true));
    private final BooleanSetting showDirection = setting(new BooleanSetting("showDirection", true));
    private final ModuleContext ctx;

    public CoordinatesModule(ModuleContext ctx) {
        super("coordinates", Category.HUD, "compass", false, true);
        this.ctx = ctx;
        hud(
                new TextHudElement(
                        "coordinates",
                        new HudPosition(Anchor.TOP_LEFT, 4, 58, 1),
                        ctx.style,
                        this::lines,
                        () ->
                                Arrays.asList(
                                        "X: 128.5",
                                        "Y: 64.0",
                                        "Z: -42.3",
                                        ctx.t("direction.north") + " (-Z)",
                                        "Plains"),
                        () -> game.inWorld() && !QolModules.Streamer.on()));
    }

    /** Direção cardeal a partir do yaw do Minecraft (0 = sul). */
    public static String directionKey(float yaw) {
        int i = Math.floorMod(Math.round(yaw / 90f), 4);
        return new String[] {
                    "direction.south", "direction.west", "direction.north", "direction.east"
                }
                [i];
    }

    private static String axis(float yaw) {
        int i = Math.floorMod(Math.round(yaw / 90f), 4);
        return new String[] {"+Z", "-X", "-Z", "+X"}[i];
    }

    private List<String> lines() {
        if (!game.inWorld()) {
            return new ArrayList<>();
        }
        List<String> out = new ArrayList<>();
        out.add(String.format(Locale.ROOT, "X: %.1f", game.x()));
        out.add(String.format(Locale.ROOT, "Y: %.1f", game.y()));
        out.add(String.format(Locale.ROOT, "Z: %.1f", game.z()));
        if (showDirection.on()) {
            out.add(ctx.t(directionKey(game.yaw())) + " (" + axis(game.yaw()) + ")");
        }
        if (showBiome.on()) {
            out.add(game.biome());
        }
        return out;
    }
}
