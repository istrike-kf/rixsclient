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
        if (Hooks.scoreboardHidden()) {
            ci.cancel();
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
