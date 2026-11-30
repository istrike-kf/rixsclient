package dev.rixsclient.mc189.mixin;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.mc189.RixsClientMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Troca o menu principal e a tela de pausa do Minecraft pelas do Rixs Client (o menu principal do
 * Minecraft continua disponível pelo próprio menu).
 */
@Mixin(MinecraftClient.class)
public abstract class TitleScreenSwapMixin {
    @ModifyVariable(
            method = "setScreen(Lnet/minecraft/client/gui/screen/Screen;)V",
            at = @At("HEAD"),
            argsOnly = true)
    private Screen rixs$mainMenu(Screen screen) {
        if (screen instanceof TitleScreen && RixsClientMod.core() == null) {
            // O menu principal abre no fim da inicialização: liga o client agora.
            RixsClientMod.init();
        }
        RixsCore core = RixsClientMod.core();
        MinecraftClient client = (MinecraftClient) (Object) this;
        // Esc nas telas do menu chama setScreen(null); sem mundo aberto, o jogo trocaria por um
        // TitleScreen depois deste ponto. Já entrega o menu da Rixs aqui.
        if (screen == null && client.world == null && core != null && core.customMainMenu()) {
            return dev.rixsclient.mc189.MenuActions.screen(core);
        }
        if (screen instanceof net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen
                && core != null) {
            if (dev.rixsclient.mc189.RixsServersScreen.vanillaOnce) {
                dev.rixsclient.mc189.RixsServersScreen.vanillaOnce = false;
                return screen;
            }
            return new dev.rixsclient.mc189.RixsServersScreen(client.currentScreen, core);
        }
        if (screen instanceof net.minecraft.client.gui.screen.GameMenuScreen && core != null) {
            return dev.rixsclient.mc189.PauseActions.screen(core);
        }
        if (!(screen instanceof TitleScreen) || core == null || !core.customMainMenu()) {
            return screen;
        }
        return dev.rixsclient.mc189.MenuActions.screen(core);
    }
}
