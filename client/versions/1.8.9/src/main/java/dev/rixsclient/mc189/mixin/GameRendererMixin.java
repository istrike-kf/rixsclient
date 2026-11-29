package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** Campo de visão do mundo (não da mão): o Zoom divide aqui. */
    @Inject(method = "getFov(FZ)F", at = @At("RETURN"), cancellable = true)
    private void rixs$fov(float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (changingFov) {
            cir.setReturnValue(Hooks.fov(cir.getReturnValueF()));
        }
    }
}
