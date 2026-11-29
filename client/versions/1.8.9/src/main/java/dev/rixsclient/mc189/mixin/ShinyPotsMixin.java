package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PotionItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shiny Pots: poções com brilho de encantamento. */
@Mixin(PotionItem.class)
public abstract class ShinyPotsMixin {
    @Inject(
            method = "hasEnchantmentGlint(Lnet/minecraft/item/ItemStack;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void rixs$glint(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (Hooks.on("shinypots")) {
            cir.setReturnValue(true);
        }
    }
}
