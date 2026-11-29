package dev.rixsclient.mc189.mixin;

import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Para reaproveitar o panorama desfocado do menu do Minecraft no menu do Rixs. */
@Mixin(TitleScreen.class)
public interface TitleScreenAccessor {
    @Invoker("renderBackground")
    void rixs$renderPanorama(int mouseX, int mouseY, float delta);

    @Accessor("ticks")
    void rixs$setTicks(int ticks);
}
