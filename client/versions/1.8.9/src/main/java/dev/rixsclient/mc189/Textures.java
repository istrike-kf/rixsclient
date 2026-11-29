package dev.rixsclient.mc189;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Imagens do próprio mod. Sem a Legacy Fabric API, a 1.8.9 não lê texturas de dentro de mods; então
 * lemos o PNG do jar e registramos como textura dinâmica (uma vez só).
 */
public final class Textures {
    private static final Map<String, Identifier> CACHE = new HashMap<>();

    private Textures() {}

    /**
     * {@code path} relativo a {@code assets/rixsclient/textures/}, sem ".png". Nulo se não existir.
     */
    public static Identifier get(String path) {
        if (CACHE.containsKey(path)) {
            return CACHE.get(path);
        }
        Identifier id = null;
        try (InputStream in =
                Textures.class.getResourceAsStream(
                        "/assets/rixsclient/textures/" + path + ".png")) {
            if (in != null) {
                BufferedImage img = ImageIO.read(in);
                id =
                        MinecraftClient.getInstance()
                                .getTextureManager()
                                .registerDynamicTexture(
                                        "rixsclient_" + path.replace('/', '_'),
                                        new NativeImageBackedTexture(img));
            }
        } catch (Exception e) {
            id = null;
        }
        CACHE.put(path, id);
        return id;
    }
}
