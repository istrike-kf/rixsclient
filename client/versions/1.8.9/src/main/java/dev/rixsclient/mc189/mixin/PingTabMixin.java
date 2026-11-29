package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ping em milissegundos no Tab. */
@Mixin(PlayerListHud.class)
public abstract class PingTabMixin {
    @Inject(
            method = "renderLatencyIcon(IIILnet/minecraft/client/network/PlayerListEntry;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void rixs$ping(int width, int x, int y, PlayerListEntry entry, CallbackInfo ci) {
        if (Hooks.pingTab(width, x, y, entry.getLatency())) {
            ci.cancel();
        }
    }
}
