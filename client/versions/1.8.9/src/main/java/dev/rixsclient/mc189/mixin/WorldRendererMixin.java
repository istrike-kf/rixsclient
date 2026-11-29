package dev.rixsclient.mc189.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.render.WorldRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Contorno de bloco: cor e espessura. */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Redirect(
            method =
                    "drawBlockOutline(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/hit/BlockHitResult;IF)V",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/platform/GlStateManager;color(FFFF)V"))
    private void rixs$color(float r, float g, float b, float a) {
        float[] c = Hooks.outlineColor();
        if (c == null) {
            GlStateManager.color(r, g, b, a);
        } else {
            GlStateManager.color(c[0], c[1], c[2], c[3]);
        }
    }

    @Redirect(
            method =
                    "drawBlockOutline(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/hit/BlockHitResult;IF)V",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glLineWidth(F)V"))
    private void rixs$width(float width) {
        GL11.glLineWidth(Hooks.outlineWidth(width));
    }

    @Redirect(
            method =
                    "drawBlockOutline(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/hit/BlockHitResult;IF)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/render/WorldRenderer;drawBox(Lnet/minecraft/util/math/Box;)V"),
            require = 0)
    private void rixs$fill(net.minecraft.util.math.Box box) {
        Hooks.fillBox(box);
        WorldRenderer.drawBox(box);
    }
}
