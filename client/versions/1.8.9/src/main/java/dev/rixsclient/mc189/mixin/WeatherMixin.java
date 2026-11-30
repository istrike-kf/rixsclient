package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turbo: sem desenhar chuva e neve (o som continua). */
@Mixin(GameRenderer.class)
public abstract class WeatherMixin {
    @Inject(method = "renderWeather(F)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void rixs$weather(float tickDelta, CallbackInfo ci) {
        if (Hooks.noWeather()) {
            ci.cancel();
        }
    }
}
