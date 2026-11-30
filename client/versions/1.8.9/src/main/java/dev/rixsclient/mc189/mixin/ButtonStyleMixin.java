package dev.rixsclient.mc189.mixin;

import dev.rixsclient.mc189.Hooks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Botões do Minecraft com o estilo do Rixs (brilho e barra animados). */
@Mixin(ButtonWidget.class)
public abstract class ButtonStyleMixin {
    @Shadow protected int width;
    @Shadow protected int height;
    @Shadow public int x;
    @Shadow public int y;
    @Shadow public String message;
    @Shadow public boolean active;
    @Shadow public boolean visible;
    @Shadow protected boolean hovered;

    @Shadow
    protected abstract void mouseDragged(MinecraftClient client, int mouseX, int mouseY);

    @Unique private float rixs$hover;
    @Unique private long rixs$last;

    @Inject(
            method = "render(Lnet/minecraft/client/MinecraftClient;II)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void rixs$render(MinecraftClient client, int mouseX, int mouseY, CallbackInfo ci) {
        if (!Hooks.styledButtons()) {
            return;
        }
        ci.cancel();
        if (!visible) {
            return;
        }
        hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        long now = System.currentTimeMillis();
        float dt = rixs$last == 0 ? 16 : now - rixs$last;
        rixs$last = now;
        float k = 1 - (float) Math.exp(-dt / 1000f * 14);
        rixs$hover += ((hovered ? 1 : 0) - rixs$hover) * k;
        Hooks.drawButton(x, y, width, height, message, active, rixs$hover);
        // Sliders (opções) desenham o marcador aqui, antes do texto.
        Hooks.sliderBox = new int[] {x, y, width, height, 0};
        try {
            mouseDragged(client, mouseX, mouseY);
        } finally {
            Hooks.sliderBox = null;
        }
        Hooks.drawButtonLabel(x, y, width, height, message, active, rixs$hover);
    }
}
