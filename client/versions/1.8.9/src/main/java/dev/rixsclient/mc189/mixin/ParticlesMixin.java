package dev.rixsclient.mc189.mixin;

import dev.rixsclient.common.modules.QolModules;
import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Partículas: multiplica as de crítico e, se quiser, mostra as de afiação em todo golpe. */
@Mixin(PlayerEntity.class)
public abstract class ParticlesMixin {
    @Shadow
    public abstract void addCritParticles(Entity target);

    @Shadow
    public abstract void addEnchantedHitParticles(Entity target);

    @Unique private static boolean rixs$repeating;

    @Inject(
            method = "addCritParticles(Lnet/minecraft/entity/Entity;)V",
            at = @At("TAIL"),
            require = 0)
    private void rixs$crit(Entity target, CallbackInfo ci) {
        QolModules.Particles p = Hooks.particles();
        if (p == null || rixs$repeating || (Object) this != MinecraftClient.getInstance().player) {
            return;
        }
        rixs$repeating = true;
        try {
            for (int i = 1; i < p.multiplier(); i++) {
                addCritParticles(target);
            }
            if (p.alwaysSharp()) {
                addEnchantedHitParticles(target);
            }
        } finally {
            rixs$repeating = false;
        }
    }
}
