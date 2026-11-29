package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Durabilidade na hotbar e esconder a barra de chefe. */
@Mixin(InGameHud.class)
public abstract class HudExtrasMixin {
    @Inject(
            method = "renderHotbarItem(IIIFLnet/minecraft/entity/player/PlayerEntity;)V",
            at = @At("TAIL"),
            require = 0)
    private void rixs$durability(
            int slot, int x, int y, float tickDelta, PlayerEntity player, CallbackInfo ci) {
        Hooks.durability(slot, x, y);
    }

    @Inject(method = "renderBossBar()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$bossBar(CallbackInfo ci) {
        if (Hooks.hideBossBar()) {
            ci.cancel();
        }
    }
}
