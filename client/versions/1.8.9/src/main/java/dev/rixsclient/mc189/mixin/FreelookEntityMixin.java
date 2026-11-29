package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook: com a tecla segurada, o mouse gira a câmera e não o personagem. */
@Mixin(Entity.class)
public abstract class FreelookEntityMixin {
    @Inject(method = "increaseTransforms(FF)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$turn(float yaw, float pitch, CallbackInfo ci) {
        if (Hooks.freelookTurn(this, yaw, pitch)) {
            ci.cancel();
        }
    }
}
