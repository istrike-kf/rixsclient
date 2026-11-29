package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FOV fixo: sem mudança ao correr, com velocidade ou com o arco. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class FixedFovMixin {
    @Inject(method = "getSpeed()F", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$fov(CallbackInfoReturnable<Float> cir) {
        if (Hooks.fixedFov()) {
            cir.setReturnValue(1.0f);
        }
    }
}
