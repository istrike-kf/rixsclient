package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void rixs$tickStart(CallbackInfo ci) {
        Hooks.tick(true);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void rixs$tickEnd(CallbackInfo ci) {
        Hooks.tick(false);
    }

    /** A rodinha do mouse pode ser usada por um módulo (ex.: ajustar o Zoom). */
    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/entity/player/PlayerInventory;scrollInHotbar(I)V"))
    private void rixs$scroll(PlayerInventory inventory, int amount) {
        if (!Hooks.scroll(amount)) {
            inventory.scrollInHotbar(amount);
        }
    }
}
