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

    /**
     * Quadro {@code index} de uma textura animada com {@code frames} quadros empilhados na
     * vertical. Cada quadro vira uma textura própria (carregada uma vez).
     */
    public static Identifier frame(String path, int index, int frames) {
        String key = path + "#" + index;
        if (CACHE.containsKey(key)) {
            return CACHE.get(key);
        }
        Identifier id = null;
        try (InputStream in =
                Textures.class.getResourceAsStream(
                        "/assets/rixsclient/textures/" + path + ".png")) {
            if (in != null) {
                BufferedImage img = ImageIO.read(in);
                int h = img.getHeight() / frames;
                for (int f = 0; f < frames; f++) {
                    BufferedImage part = img.getSubimage(0, f * h, img.getWidth(), h);
                    BufferedImage copy =
                            new BufferedImage(img.getWidth(), h, BufferedImage.TYPE_INT_ARGB);
                    copy.getGraphics().drawImage(part, 0, 0, null);
                    Identifier fid =
                            MinecraftClient.getInstance()
                                    .getTextureManager()
                                    .registerDynamicTexture(
                                            "rixsclient_" + path.replace('/', '_') + "_" + f,
                                            new NativeImageBackedTexture(copy));
                    CACHE.put(path + "#" + f, fid);
                }
                id = CACHE.get(key);
            }
        } catch (Exception e) {
            id = null;
        }
        CACHE.put(key, id);
        return id;
    }
}
