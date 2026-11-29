package dev.rixsclient.mc189.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item Physics: itens no chão deitados, sem girar nem flutuar. */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemPhysicsMixin {
    @Shadow
    protected abstract int method_10222(ItemStack stack);

    @Inject(
            method =
                    "method_10221(Lnet/minecraft/entity/ItemEntity;DDDFLnet/minecraft/client/render/model/BakedModel;)I",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void rixs$physics(
            ItemEntity item,
            double x,
            double y,
            double z,
            float tickDelta,
            BakedModel model,
            CallbackInfoReturnable<Integer> cir) {
        if (!Hooks.on("itemphysics")) {
            return;
        }
        ItemStack stack = item.getItemStack();
        if (stack == null || stack.getItem() == null) {
            return;
        }
        int count = method_10222(stack);
        boolean block = model.hasDepth();
        // Cada item com um ângulo fixo próprio (sem girar).
        float angle = (item.getEntityId() * 37 % 360);
        GlStateManager.translate((float) x, (float) y + (block ? 0.125f : 0.02f), (float) z);
        GlStateManager.rotate(angle, 0f, 1f, 0f);
        if (!block) {
            GlStateManager.rotate(90f, 1f, 0f, 0f);
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
        cir.setReturnValue(count);
    }
}
