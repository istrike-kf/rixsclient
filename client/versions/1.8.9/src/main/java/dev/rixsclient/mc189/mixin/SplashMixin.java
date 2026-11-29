package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Tela de abertura do Rixs no lugar da logo da Mojang. */
@Mixin(MinecraftClient.class)
public abstract class SplashMixin {
    @Redirect(
            method = "loadLogo(Lnet/minecraft/client/texture/TextureManager;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/MinecraftClient;drawLogo(IIIIIIIIII)V"),
            require = 0)
    private void rixs$splash(
            MinecraftClient self,
            int x,
            int y,
            int u,
            int v,
            int w,
            int h,
            int r,
            int g,
            int b,
            int a) {
        Window window = new Window(self);
        Hooks.splash((int) window.getScaledWidth(), (int) window.getScaledHeight());
    }
}
