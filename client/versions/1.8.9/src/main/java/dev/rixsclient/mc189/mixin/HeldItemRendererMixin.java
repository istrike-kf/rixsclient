package dev.rixsclient.mc189.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fogo baixo: desce o fogo da tela. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFireOverlay(F)V", at = @At("HEAD"))
    private void rixs$fireStart(float tickDelta, CallbackInfo ci) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, -Hooks.lowFire(), 0f);
    }

    @Inject(method = "renderFireOverlay(F)V", at = @At("RETURN"))
    private void rixs$fireEnd(float tickDelta, CallbackInfo ci) {
        GlStateManager.popMatrix();
    }
}
