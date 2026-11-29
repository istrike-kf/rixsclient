package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "render(F)V", at = @At("TAIL"))
    private void rixs$renderHud(float tickDelta, CallbackInfo ci) {
        Hooks.renderHud(tickDelta);
    }

    /** Quando a mira padrão seria desenhada, a mira personalizada pode tomar o lugar. */
    @Inject(method = "showCrosshair()Z", at = @At("RETURN"), cancellable = true)
    private void rixs$crosshair(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !Hooks.crosshair()) {
            cir.setReturnValue(false);
        }
    }
}
