package dev.rixsclient.mc189.mixin;

import dev.rixsclient.common.modules.QolModules;
import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook (câmera) e "Sem tremida" na câmera do jogo. */
@Mixin(GameRenderer.class)
public abstract class FreelookCameraMixin {
    private static float rixs$yaw(Entity e, float real) {
        QolModules.Freelook f = Hooks.freelook();
        return f != null && e == MinecraftClient.getInstance().getCameraEntity() ? f.yaw() : real;
    }

    private static float rixs$pitch(Entity e, float real) {
        QolModules.Freelook f = Hooks.freelook();
        return f != null && e == MinecraftClient.getInstance().getCameraEntity() ? f.pitch() : real;
    }

    @Redirect(
            method = "transformCamera(F)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;yaw:F"),
            require = 0)
    private float rixs$cameraYaw(Entity e) {
        return rixs$yaw(e, e.yaw);
    }

    @Redirect(
            method = "transformCamera(F)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevYaw:F"),
            require = 0)
    private float rixs$cameraPrevYaw(Entity e) {
        return rixs$yaw(e, e.prevYaw);
    }

    @Redirect(
            method = "transformCamera(F)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;pitch:F"),
            require = 0)
    private float rixs$cameraPitch(Entity e) {
        return rixs$pitch(e, e.pitch);
    }

    @Redirect(
            method = "transformCamera(F)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevPitch:F"),
            require = 0)
    private float rixs$cameraPrevPitch(Entity e) {
        return rixs$pitch(e, e.prevPitch);
    }

    @Inject(method = "bobViewWhenHurt(F)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$noHurtCam(float tickDelta, CallbackInfo ci) {
        if (Hooks.noHurtCam()) {
            ci.cancel();
        }
    }
}
