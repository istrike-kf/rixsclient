package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Toda tecla e botão do mouse durante o jogo passa por aqui. Só lemos; nada é alterado. */
@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
    @Inject(method = "setKeyPressed(IZ)V", at = @At("HEAD"))
    private static void rixs$onKey(int code, boolean pressed, CallbackInfo ci) {
        Hooks.key(code, pressed);
    }
}
