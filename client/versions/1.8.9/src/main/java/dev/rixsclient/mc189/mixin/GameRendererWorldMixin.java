package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.WorldOverlays;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Desenhos no mundo depois das entidades e antes da mão (bordas de chunk). */
@Mixin(GameRenderer.class)
public abstract class GameRendererWorldMixin {
    @Inject(
            method = "renderWorld(IFJ)V",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/render/GameRenderer;renderHand(FI)V"))
    private void rixs$overlays(int anaglyph, float tickDelta, long limit, CallbackInfo ci) {
        WorldOverlays.render(tickDelta);
    }
}
