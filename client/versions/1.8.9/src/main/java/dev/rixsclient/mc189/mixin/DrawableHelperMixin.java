package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Telas do Minecraft e do OptiFine no padrão da Rixs: o título (texto centralizado no topo) sai na
 * fonte da Rixs com o corte embaixo, as telas de conexão viram a tela de carregamento e o marcador
 * dos sliders vira o bloco inclinado da Rixs.
 */
@Mixin(DrawableHelper.class)
public abstract class DrawableHelperMixin {
    @Inject(
            method =
                    "drawCenteredString(Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void rixs$centered(
            TextRenderer font, String text, int x, int y, int color, CallbackInfo ci) {
        if (text == null || !Hooks.styledButtons()) {
            return;
        }
        Screen screen = MinecraftClient.getInstance().currentScreen;
        if (screen == null || (Object) this != screen) {
            return;
        }
        if (Hooks.isLoadingScreen(screen)) {
            Hooks.loadingText = text;
            ci.cancel();
            return;
        }
        if (y <= 24 && (color & 0xFFFFFF) == 0xFFFFFF && !text.isEmpty()) {
            Hooks.screenTitle(text, x, y);
            ci.cancel();
        }
    }

    @Inject(method = "drawTexture(IIIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$texture(int x, int y, int u, int v, int w, int h, CallbackInfo ci) {
        if (Hooks.sliderBox == null) {
            return;
        }
        // O marcador do slider são dois pedaços de 4 px: o primeiro dá a posição.
        if (Hooks.sliderBox[4] == 0) {
            Hooks.sliderBox[4] = 1;
            Hooks.sliderKnob(x);
        }
        ci.cancel();
    }
}
