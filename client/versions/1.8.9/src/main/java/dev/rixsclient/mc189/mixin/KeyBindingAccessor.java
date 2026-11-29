package dev.rixsclient.mc189.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Permite "segurar" uma tecla (Toggle Sprint), como se o jogador estivesse apertando. */
@Mixin(KeyBinding.class)
public interface KeyBindingAccessor {
    @Accessor("pressed")
    void rixs$setPressed(boolean pressed);
}
