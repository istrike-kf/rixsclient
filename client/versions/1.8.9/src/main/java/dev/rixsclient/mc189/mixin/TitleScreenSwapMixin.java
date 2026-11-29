package dev.rixsclient.mc189.mixin;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.ui.MainMenuScreen;
import dev.rixsclient.mc189.ModVersion;
import dev.rixsclient.mc189.RixsClientMod;
import dev.rixsclient.mc189.RixsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.SettingsScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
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
        if (screen instanceof net.minecraft.client.gui.screen.GameMenuScreen && core != null) {
            return dev.rixsclient.mc189.PauseActions.screen(core);
        }
        if (!(screen instanceof TitleScreen) || core == null || !core.customMainMenu()) {
            return screen;
        }
        MinecraftClient mc = (MinecraftClient) (Object) this;
        MainMenuScreen.Actions actions =
                new MainMenuScreen.Actions() {
                    @Override
                    public void singleplayer() {
                        mc.setScreen(new SelectWorldScreen(mc.currentScreen));
                    }

                    @Override
                    public void multiplayer() {
                        mc.setScreen(new MultiplayerScreen(mc.currentScreen));
                    }

                    @Override
                    public void options() {
                        mc.setScreen(new SettingsScreen(mc.currentScreen, mc.options));
                    }

                    @Override
                    public void quit() {
                        mc.scheduleStop();
                    }

                    @Override
                    public boolean panorama(float width, float height, float mx, float my) {
                        return dev.rixsclient.mc189.Panorama.render(
                                (int) width, (int) height, (int) mx, (int) my);
                    }

                    @Override
                    public String accountName() {
                        return mc.getSession().getUsername();
                    }

                    @Override
                    public String accountType() {
                        String token = mc.getSession().getAccessToken();
                        return token == null || token.length() < 8 ? "Offline" : "Microsoft";
                    }

                    @Override
                    public String versionLine() {
                        String of = ModVersion.optifine() ? " · OptiFine" : "";
                        return "Rixs Client " + ModVersion.get() + of;
                    }
                };
        return new RixsScreen(core, new MainMenuScreen(core, actions));
    }
}
