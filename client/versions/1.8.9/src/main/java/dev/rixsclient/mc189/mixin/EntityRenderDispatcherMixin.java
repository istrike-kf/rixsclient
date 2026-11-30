package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Culling;
import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.render.CameraView;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entity Culling: entidades atrás de paredes não são desenhadas. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(
            method =
                    "shouldRender(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/CameraView;DDD)Z",
            at = @At("RETURN"),
            cancellable = true)
    private void rixs$cull(
            Entity entity,
            CameraView view,
            double x,
            double y,
            double z,
            CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        if (Hooks.entityTooFar(entity, x, y, z)
                || (Hooks.entityCulling() && Culling.hidden(entity, x, y, z))) {
            cir.setReturnValue(false);
        }
    }
}
