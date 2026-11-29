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
    /** O jogo terminou de iniciar: liga o Rixs Client. */
    @Inject(method = "initializeGame()V", at = @At("TAIL"))
    private void rixs$init(CallbackInfo ci) {
        dev.rixsclient.mc189.RixsClientMod.init();
    }

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void rixs$tickStart(CallbackInfo ci) {
        Hooks.tick(true);
    }

    @Inject(method = "tick()V", at = @At("TAIL"))
    private void rixs$tickEnd(CallbackInfo ci) {
        Hooks.tick(false);
    }

    /** A rodinha do mouse pode ser usada por um módulo (ex.: ajustar o Zoom). */
    @Redirect(
            method = "tick()V",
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
