package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Hit Color: a cor (1, 0, 0, 0.3) do flash de dano. */
@Mixin(LivingEntityRenderer.class)
public abstract class HitColorMixin {
    private static final String M = "method_10252(Lnet/minecraft/entity/LivingEntity;FZ)Z";

    @ModifyConstant(method = M, constant = @Constant(floatValue = 1.0f, ordinal = 0), require = 0)
    private float rixs$red(float v) {
        return Hooks.hitColor(0, v);
    }

    @ModifyConstant(method = M, constant = @Constant(floatValue = 0.0f, ordinal = 0), require = 0)
    private float rixs$green(float v) {
        return Hooks.hitColor(1, v);
    }

    @ModifyConstant(method = M, constant = @Constant(floatValue = 0.0f, ordinal = 1), require = 0)
    private float rixs$blue(float v) {
        return Hooks.hitColor(2, v);
    }

    @ModifyConstant(method = M, constant = @Constant(floatValue = 0.3f), require = 0)
    private float rixs$alpha(float v) {
        return Hooks.hitColor(3, v);
    }
}
