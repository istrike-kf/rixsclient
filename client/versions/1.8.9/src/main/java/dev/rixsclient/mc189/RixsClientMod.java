package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

/** Ponto de entrada do Rixs Client na 1.8.9. */
public final class RixsClientMod implements ClientModInitializer {
    private static RixsCore core;

    /** Núcleo do client (nulo até o jogo terminar de iniciar). */
    public static RixsCore core() {
        return core;
    }

    @Override
    public void onInitializeClient() {
        McGame game = new McGame();
        core =
                new RixsCore(
                        game,
                        FabricLoader.getInstance().getConfigDir().resolve("rixsclient"),
                        ui -> MinecraftClient.getInstance().setScreen(new RixsScreen(core, ui)));
        String version =
                FabricLoader.getInstance()
                        .getModContainer("rixsclient")
                        .map(c -> c.getMetadata().getVersion().getFriendlyString())
                        .orElse("dev");
        core.startIpc(
                System.getenv("RIXSCLIENT_IPC_PATH"),
                System.getenv("RIXSCLIENT_IPC_SECRET"),
                version,
                "1.8.9");
    }
}
