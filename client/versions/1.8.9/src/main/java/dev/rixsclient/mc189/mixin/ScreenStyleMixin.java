package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fundo cinematográfico do Rixs em todas as telas do Minecraft (servidores, opções...). */
@Mixin(Screen.class)
public abstract class ScreenStyleMixin {
    @Shadow protected MinecraftClient client;
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderBackground(I)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$background(int alpha, CallbackInfo ci) {
        if (rixs$loading()) {
            ci.cancel();
            return;
        }
        if (Hooks.styledBackground(client != null && client.world != null, width, height)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderDirtBackground(I)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$dirt(int alpha, CallbackInfo ci) {
        if (rixs$loading()) {
            ci.cancel();
            return;
        }
        if (Hooks.styledBackground(false, width, height)) {
            ci.cancel();
        }
    }

    /** Conexão, terreno e progresso: desenha a tela de carregamento da Rixs. */
    @org.spongepowered.asm.mixin.Unique
    private boolean rixs$loading() {
        if (!Hooks.isLoadingScreen(this) || !Hooks.styledBackgroundOn()) {
            return false;
        }
        Hooks.loading(width, height, Hooks.loadingText, "", -1);
        return true;
    }
}
