package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.ui.MainMenuScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.SettingsScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;

/** Ações do menu principal do Rixs na 1.8.9. */
public final class MenuActions implements MainMenuScreen.Actions {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final RixsCore core;

    private MenuActions(RixsCore core) {
        this.core = core;
    }

    /** O menu principal do Rixs, pronto para abrir. */
    public static RixsScreen screen(RixsCore core) {
        return new RixsScreen(core, new MainMenuScreen(core, new MenuActions(core)));
    }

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
        return dev.rixsclient.mc189.Panorama.render((int) width, (int) height, (int) mx, (int) my);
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
        return "Rixs Client " + ModVersion.get() + " (1.8.9)" + of;
    }

    @Override
    public dev.rixsclient.common.ui.AccountScreen.Actions accounts() {
        return new dev.rixsclient.common.ui.AccountScreen.Actions() {
            @Override
            public String current() {
                return mc.getSession().getUsername();
            }

            @Override
            public void switchTo(String nick) {
                dev.rixsclient.mc189.Sessions.switchTo(nick);
            }
        };
    }

    @Override
    public void cosmetics() {
        mc.setScreen(
                new RixsScreen(
                        core,
                        new dev.rixsclient.common.ui.CosmeticsScreen(
                                core, Hooks::drawPlayer, new MainMenuScreen(core, this))));
    }
}
