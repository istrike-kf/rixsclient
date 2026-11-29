package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.texture.SpriteAtlasTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Desligar as texturas animadas (desempenho em PC fraco). */
@Mixin(SpriteAtlasTexture.class)
public abstract class SpriteAtlasTextureMixin {
    @Inject(method = "update()V", at = @At("HEAD"), cancellable = true)
    private void rixs$animations(CallbackInfo ci) {
        if (!Hooks.textureAnimations()) {
            ci.cancel();
        }
    }
}
