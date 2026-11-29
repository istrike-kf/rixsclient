package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.Window;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Módulo Scoreboard: esconder tudo ou só os números vermelhos. */
@Mixin(InGameHud.class)
public abstract class ScoreboardMixin {
    @Inject(
            method =
                    "renderScoreboardObjective(Lnet/minecraft/scoreboard/ScoreboardObjective;Lnet/minecraft/client/util/Window;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void rixs$hide(ScoreboardObjective objective, Window window, CallbackInfo ci) {
        rixs$pushed = false;
        if (Hooks.scoreboardHidden()) {
            ci.cancel();
            return;
        }
        dev.rixsclient.common.modules.WorldModules.Scoreboard sb = Hooks.scoreboard();
        if (sb == null) {
            return;
        }
        float[] t = sb.transform();
        float w = (float) window.getScaledWidth();
        float h = (float) window.getScaledHeight();
        com.mojang.blaze3d.platform.GlStateManager.pushMatrix();
        com.mojang.blaze3d.platform.GlStateManager.translate(w + t[1], h / 2f + t[2], 0f);
        com.mojang.blaze3d.platform.GlStateManager.scale(t[0], t[0], 1f);
        com.mojang.blaze3d.platform.GlStateManager.translate(-w, -h / 2f, 0f);
        rixs$pushed = true;
    }

    @org.spongepowered.asm.mixin.Unique private boolean rixs$pushed;

    @Inject(
            method =
                    "renderScoreboardObjective(Lnet/minecraft/scoreboard/ScoreboardObjective;Lnet/minecraft/client/util/Window;)V",
            at = @At("RETURN"))
    private void rixs$end(ScoreboardObjective objective, Window window, CallbackInfo ci) {
        if (rixs$pushed) {
            rixs$pushed = false;
            com.mojang.blaze3d.platform.GlStateManager.popMatrix();
        }
    }

    /** O segundo texto desenhado em cada linha é o número (à direita). */
    @Redirect(
            method =
                    "renderScoreboardObjective(Lnet/minecraft/scoreboard/ScoreboardObjective;Lnet/minecraft/client/util/Window;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I",
                            ordinal = 1))
    private int rixs$numbers(TextRenderer renderer, String text, int x, int y, int color) {
        return Hooks.scoreboardHideNumbers() ? 0 : renderer.draw(text, x, y, color);
    }
}
