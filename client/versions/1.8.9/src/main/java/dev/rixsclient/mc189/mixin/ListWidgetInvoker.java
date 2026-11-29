package dev.rixsclient.mc189.mixin;

import net.minecraft.client.gui.widget.ListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ListWidget.class)
public interface ListWidgetInvoker {
    @Invoker("renderHoleBackground")
    void rixs$renderHoleBackground(int top, int bottom, int alphaTop, int alphaBottom);
}
