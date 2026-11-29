package dev.rixsclient.mc189;

import dev.rixsclient.mc189.mixin.TitleScreenAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;

/** Panorama girando e desfocado (o do menu do Minecraft), desenhado atrás do menu do Rixs. */
public final class Panorama {
    private static TitleScreen screen;
    private static int lastW;
    private static int lastH;
    private static boolean broken;

    private Panorama() {}

    public static boolean render(int width, int height, int mouseX, int mouseY) {
        if (broken) {
            return false;
        }
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (screen == null || width != lastW || height != lastH) {
                screen = new TitleScreen();
                screen.init(mc, width, height);
                lastW = width;
                lastH = height;
            }
            // Gira devagar e no mesmo ritmo, qualquer que seja o FPS.
            long now = System.currentTimeMillis();
            ((TitleScreenAccessor) screen).rixs$setTicks((int) (now / 50));
            ((TitleScreenAccessor) screen).rixs$renderPanorama(mouseX, mouseY, (now % 50) / 50f);
            return true;
        } catch (Throwable t) {
            broken = true; // sem panorama: o menu usa o fundo do Rixs
            return false;
        }
    }
}
