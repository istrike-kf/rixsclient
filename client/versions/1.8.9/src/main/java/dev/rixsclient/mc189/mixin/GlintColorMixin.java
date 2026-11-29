package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.render.item.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Cor do brilho dos itens encantados. */
@Mixin(ItemRenderer.class)
public abstract class GlintColorMixin {
    @ModifyConstant(
            method = "renderGlint(Lnet/minecraft/client/render/model/BakedModel;)V",
            constant = @Constant(intValue = -8372020),
            require = 0)
    private int rixs$glint(int vanilla) {
        return Hooks.glintColor(vanilla);
    }
}
