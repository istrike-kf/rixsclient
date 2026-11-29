package dev.rixsclient.mc189.mixin;

import dev.rixsclient.common.modules.QolModules;
import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Animações da 1.7: na 1.8 o braço não balança enquanto você bloqueia, come ou puxa o arco; aqui
 * ele volta a balançar (blockhit).
 */
@Mixin(HeldItemRenderer.class)
public abstract class OldAnimationsMixin {
    @Shadow
    protected abstract void applyEquipAndSwingOffset(float equip, float swing);

    @Unique private static float rixs$tickDelta;

    @Inject(method = "renderArmHoldingItem(F)V", at = @At("HEAD"), require = 0)
    private void rixs$capture(float tickDelta, CallbackInfo ci) {
        rixs$tickDelta = tickDelta;
    }

    @Unique
    private static float rixs$swing(boolean enabled, float vanilla) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return enabled && mc.player != null
                ? mc.player.getHandSwingProgress(rixs$tickDelta)
                : vanilla;
    }

    private static final String TARGET =
            "Lnet/minecraft/client/render/item/HeldItemRenderer;applyEquipAndSwingOffset(FF)V";

    @Redirect(
            method = "renderArmHoldingItem(F)V",
            at = @At(value = "INVOKE", target = TARGET, ordinal = 1),
            require = 0)
    private void rixs$eat(HeldItemRenderer self, float equip, float swing) {
        QolModules.OldAnimations a = Hooks.oldAnimations();
        applyEquipAndSwingOffset(equip, rixs$swing(a != null && a.eating(), swing));
    }

    @Redirect(
            method = "renderArmHoldingItem(F)V",
            at = @At(value = "INVOKE", target = TARGET, ordinal = 2),
            require = 0)
    private void rixs$block(HeldItemRenderer self, float equip, float swing) {
        QolModules.OldAnimations a = Hooks.oldAnimations();
        applyEquipAndSwingOffset(equip, rixs$swing(a != null && a.blockHit(), swing));
    }

    @Redirect(
            method = "renderArmHoldingItem(F)V",
            at = @At(value = "INVOKE", target = TARGET, ordinal = 3),
            require = 0)
    private void rixs$bow(HeldItemRenderer self, float equip, float swing) {
        QolModules.OldAnimations a = Hooks.oldAnimations();
        applyEquipAndSwingOffset(equip, rixs$swing(a != null && a.bow(), swing));
    }
}
