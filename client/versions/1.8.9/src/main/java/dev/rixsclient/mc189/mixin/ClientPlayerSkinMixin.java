package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Capa e skin locais: só para o próprio jogador, só na própria tela. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class ClientPlayerSkinMixin {
    // Atenção: na yarn da 1.8.9 os nomes estão invertidos — getSkinId() devolve a CAPA
    // (o CapeFeatureRenderer usa ele) e getCapeId() devolve a SKIN.
    @Inject(
            method = "getSkinId()Lnet/minecraft/util/Identifier;",
            at = @At("HEAD"),
            cancellable = true)
    private void rixs$cape(CallbackInfoReturnable<Identifier> cir) {
        Identifier id = Hooks.cape(this);
        if (id != null) {
            cir.setReturnValue(id);
        }
    }

    @Inject(method = "canRenderCapeTexture()Z", at = @At("HEAD"), cancellable = true)
    private void rixs$canCape(CallbackInfoReturnable<Boolean> cir) {
        if (Hooks.cape(this) != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
            method = "getCapeId()Lnet/minecraft/util/Identifier;",
            at = @At("HEAD"),
            cancellable = true)
    private void rixs$skin(CallbackInfoReturnable<Identifier> cir) {
        Identifier id = Hooks.skin(this);
        if (id != null) {
            cir.setReturnValue(id);
        }
    }

    @Inject(method = "hasSkinTexture()Z", at = @At("HEAD"), cancellable = true)
    private void rixs$hasSkin(CallbackInfoReturnable<Boolean> cir) {
        if (Hooks.skin(this) != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getModel()Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private void rixs$model(CallbackInfoReturnable<String> cir) {
        String model = Hooks.skinModel(this);
        if (model != null) {
            cir.setReturnValue(model);
        }
    }
}
