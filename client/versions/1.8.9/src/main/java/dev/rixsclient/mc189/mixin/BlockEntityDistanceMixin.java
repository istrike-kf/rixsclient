package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turbo: baús, placas, cabeças e afins só até uma distância (pesam muito em lobbies). */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityDistanceMixin {
    @Inject(
            method = "renderEntity(Lnet/minecraft/block/entity/BlockEntity;FI)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void rixs$distance(BlockEntity be, float tickDelta, int stage, CallbackInfo ci) {
        if (Hooks.blockEntityTooFar(be)) {
            ci.cancel();
        }
    }
}
