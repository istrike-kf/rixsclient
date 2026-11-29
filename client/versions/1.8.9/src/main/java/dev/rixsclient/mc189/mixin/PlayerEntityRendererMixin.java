package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.CosmeticFeature;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Coloca os chapéus e as asas no renderizador do jogador. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @Inject(
            method = "<init>(Lnet/minecraft/client/render/entity/EntityRenderDispatcher;Z)V",
            at = @At("RETURN"))
    private void rixs$cosmetics(EntityRenderDispatcher dispatcher, boolean slim, CallbackInfo ci) {
        ((LivingEntityRendererAccessor) this)
                .rixs$features()
                .add(new CosmeticFeature((PlayerEntityRenderer) (Object) this));
    }
}
