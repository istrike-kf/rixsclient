package dev.rixsclient.common.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Escolhas feitas no launcher (Armário e Skins), gravadas por ele em {@code
 * config/rixsclient/launcher.json} antes de abrir o jogo.
 */
public final class LauncherBridge {
    public final String cape;
    public final String hat;
    public final String wings;

    /** Caminho da skin local (só para contas offline), ou nulo. */
    public final String skinPath;

    /** {@code classic} ou {@code slim}. */
    public final String skinModel;

    LauncherBridge(String cape, String hat, String wings, String skinPath, String skinModel) {
        this.cape = cape;
        this.hat = hat;
        this.wings = wings;
        this.skinPath = skinPath;
        this.skinModel = skinModel;
    }

    public static final LauncherBridge NONE = new LauncherBridge(null, null, null, null, "classic");

    private static String str(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
    }

    public static LauncherBridge read(Path configDir) {
        Path file = configDir.resolve("launcher.json");
        if (!Files.isRegularFile(file)) {
            return NONE;
        }
        try {
            JsonObject o =
                    new JsonParser()
                            .parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8))
                            .getAsJsonObject();
            String model = "slim".equals(str(o, "skinModel")) ? "slim" : "classic";
            String skin = str(o, "skinPath");
            if (skin != null
                    && (!skin.toLowerCase(java.util.Locale.ROOT).endsWith(".png")
                            || !Files.isRegularFile(java.nio.file.Paths.get(skin)))) {
                skin = null;
            }
            return new LauncherBridge(str(o, "cape"), str(o, "hat"), str(o, "wings"), skin, model);
        } catch (Exception e) { // NOPMD: arquivo estranho = sem escolhas do launcher
            return NONE;
        }
    }
}
