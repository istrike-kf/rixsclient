package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hora e clima só na sua tela (só no mundo do cliente; o servidor não muda). */
@Mixin(World.class)
public abstract class WorldTimeMixin {
    @Shadow @Final public boolean isClient;

    @Inject(method = "getTimeOfDay()J", at = @At("HEAD"), cancellable = true)
    private void rixs$time(CallbackInfoReturnable<Long> cir) {
        if (isClient) {
            long t = Hooks.fixedTime();
            if (t >= 0) {
                cir.setReturnValue(t);
            }
        }
    }

    @Inject(method = "getRainGradient(F)F", at = @At("HEAD"), cancellable = true)
    private void rixs$rain(float delta, CallbackInfoReturnable<Float> cir) {
        if (isClient && Hooks.clearWeather()) {
            cir.setReturnValue(0f);
        }
    }

    @Inject(method = "getThunderGradient(F)F", at = @At("HEAD"), cancellable = true)
    private void rixs$thunder(float delta, CallbackInfoReturnable<Float> cir) {
        if (isClient && Hooks.clearWeather()) {
            cir.setReturnValue(0f);
        }
    }
}
