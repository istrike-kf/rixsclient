package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.ui.PauseScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.AchievementsScreen;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;

/** As ações da tela de pausa na 1.8.9 (as mesmas da tela de pausa do Minecraft). */
public final class PauseActions implements PauseScreen.Actions {
    private final MinecraftClient mc = MinecraftClient.getInstance();

    private PauseActions() {}

    /** A tela de pausa do Rixs, pronta para abrir. */
    public static RixsScreen screen(RixsCore core) {
        return new RixsScreen(core, new PauseScreen(core, new PauseActions()));
    }

    @Override
    public void resume() {
        mc.setScreen(null);
        mc.closeScreen();
    }

    @Override
    public void cosmetics() {
        RixsCore core = RixsClientMod.core();
        mc.setScreen(
                new RixsScreen(
                        core,
                        new dev.rixsclient.common.ui.CosmeticsScreen(
                                core,
                                Hooks::drawPlayer,
                                new PauseScreen(core, new PauseActions()))));
    }

    @Override
    public void options() {
        RixsCore core = RixsClientMod.core();
        mc.setScreen(
                GameSettingsSource.screen(core, () -> mc.setScreen(PauseActions.screen(core))));
    }

    @Override
    public void stats() {
        mc.setScreen(new StatsScreen(mc.currentScreen, mc.player.getStatHandler()));
    }

    @Override
    public void achievements() {
        mc.setScreen(new AchievementsScreen(mc.currentScreen, mc.player.getStatHandler()));
    }

    @Override
    public void lan() {
        mc.setScreen(new OpenToLanScreen(mc.currentScreen));
    }

    @Override
    public boolean canLan() {
        return mc.isInSingleplayer() && mc.getServer() != null && !mc.getServer().isPublished();
    }

    @Override
    public boolean singleplayer() {
        return mc.isIntegratedServerRunning();
    }

    @Override
    public void servers() {
        mc.setScreen(new MultiplayerScreen(mc.currentScreen));
    }

    @Override
    public void disconnect() {
        boolean local = mc.isIntegratedServerRunning();
        boolean realms = mc.isConnectedToRealms();
        mc.world.disconnect();
        mc.connect(null);
        if (local) {
            mc.setScreen(new TitleScreen());
        } else if (realms) {
            new net.minecraft.realms.RealmsBridge().switchToRealms(new TitleScreen());
        } else {
            mc.setScreen(new MultiplayerScreen(new TitleScreen()));
        }
    }

    @Override
    public String place() {
        RixsCore core = RixsClientMod.core();
        if (mc.getCurrentServerEntry() != null
                && dev.rixsclient.common.modules.QolModules.Streamer.on()) {
            return core.lang().t("streamer.hidden");
        }
        if (mc.getCurrentServerEntry() != null) {
            return core.lang().t("pause.server", "name", mc.getCurrentServerEntry().address);
        }
        String level = mc.getServer() == null ? "?" : mc.getServer().getLevelName();
        return core.lang().t("pause.world", "name", level);
    }
}
