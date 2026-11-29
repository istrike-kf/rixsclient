package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LoadingScreenRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Carregamento de mundo com o visual do Rixs (anel girando e barra de progresso). */
@Mixin(LoadingScreenRenderer.class)
public abstract class LoadingScreenMixin {
    @Shadow private MinecraftClient client;
    @Shadow private String title;
    @Shadow private String field_1028;
    @Unique private int rixs$percent;

    @Inject(method = "setProgressPercentage(I)V", at = @At("HEAD"), require = 0)
    private void rixs$percent(int percent, CallbackInfo ci) {
        rixs$percent = percent;
    }

    /** Fundo de terra (1º desenho) vira a tela do Rixs; a barra cinza (2º) some. */
    @Redirect(
            method = "setProgressPercentage(I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Tessellator;draw()V"),
            require = 0)
    private void rixs$draw(Tessellator tessellator) {
        if (!Hooks.styledBackgroundOn()) {
            tessellator.draw();
            return;
        }
        boolean background = tessellator.getBuffer().getVertexCount() > 0 && rixs$first;
        tessellator.getBuffer().end();
        tessellator.getBuffer().reset();
        if (background) {
            rixs$first = false;
            Window w = new Window(client);
            Hooks.loading(
                    (int) w.getScaledWidth(),
                    (int) w.getScaledHeight(),
                    title,
                    field_1028,
                    rixs$percent);
        }
    }

    @Unique private boolean rixs$first = true;

    @Inject(method = "setProgressPercentage(I)V", at = @At("RETURN"), require = 0)
    private void rixs$reset(int percent, CallbackInfo ci) {
        rixs$first = true;
    }

    @Redirect(
            method = "setProgressPercentage(I)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/font/TextRenderer;drawWithShadow(Ljava/lang/String;FFI)I"),
            require = 0)
    private int rixs$text(TextRenderer font, String text, float x, float y, int color) {
        return Hooks.styledBackgroundOn() ? 0 : font.drawWithShadow(text, x, y, color);
    }
}
