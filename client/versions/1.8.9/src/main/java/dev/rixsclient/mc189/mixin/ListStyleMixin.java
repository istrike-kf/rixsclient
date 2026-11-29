package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.gui.widget.ListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Listas (servidores, mundos, resource packs): sem a terra, com o fundo do Rixs aparecendo. */
@Mixin(ListWidget.class)
public abstract class ListStyleMixin {
    @Shadow protected int xStart;
    @Shadow protected int xEnd;
    @Shadow protected int yStart;
    @Shadow protected int yEnd;

    /**
     * Antes das linhas da lista, pinta o fundo do Rixs por cima da terra (funciona também com o
     * OptiFine, que move o desenho da terra para outro método).
     */
    @Inject(
            method = "render(IIF)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/widget/ListWidget;renderList(IIII)V"),
            require = 0)
    private void rixs$panel(int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Hooks.listBackground(xStart, yStart, xEnd, yEnd);
    }

    /** Faixas de cima e de baixo (terra): some, o fundo do Rixs aparece. */
    @Redirect(
            method = "render(IIF)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/widget/ListWidget;renderHoleBackground(IIII)V"),
            require = 0)
    private void rixs$hole(ListWidget self, int top, int bottom, int alphaTop, int alphaBottom) {
        if (!Hooks.styledBackgroundOn()) {
            ((ListWidgetInvoker) self)
                    .rixs$renderHoleBackground(top, bottom, alphaTop, alphaBottom);
        }
    }
}
