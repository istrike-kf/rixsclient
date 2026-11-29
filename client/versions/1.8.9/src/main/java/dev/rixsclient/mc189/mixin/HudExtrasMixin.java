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

    @org.spongepowered.asm.mixin.Unique private boolean rixs$bossPushed;

    /** Boss Bar: esconder, mover e redimensionar (em volta do centro do topo). */
    @Inject(method = "renderBossBar()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$bossBar(CallbackInfo ci) {
        rixs$bossPushed = false;
        dev.rixsclient.common.modules.QolModules.BossBar b = Hooks.bossBar();
        if (b == null) {
            return;
        }
        if (b.hidden()) {
            ci.cancel();
            return;
        }
        float[] t = b.transform();
        float cx =
                (float)
                        (new net.minecraft.client.util.Window(
                                                net.minecraft.client.MinecraftClient.getInstance())
                                        .getScaledWidth()
                                / 2.0);
        com.mojang.blaze3d.platform.GlStateManager.pushMatrix();
        com.mojang.blaze3d.platform.GlStateManager.translate(cx + t[1], t[2], 0f);
        com.mojang.blaze3d.platform.GlStateManager.scale(t[0], t[0], 1f);
        com.mojang.blaze3d.platform.GlStateManager.translate(-cx, 0f, 0f);
        rixs$bossPushed = true;
    }

    @Inject(method = "renderBossBar()V", at = @At("RETURN"), require = 0)
    private void rixs$bossBarEnd(CallbackInfo ci) {
        if (rixs$bossPushed) {
            rixs$bossPushed = false;
            com.mojang.blaze3d.platform.GlStateManager.popMatrix();
        }
    }
}
