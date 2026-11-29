package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import java.io.File;
import net.minecraft.client.MinecraftClient;

/**
 * Ponto de entrada do Rixs Client na 1.8.9. Roda pelo LaunchWrapper (junto com o OptiFine): o Mixin
 * chama {@link #init()} quando o jogo termina de iniciar.
 */
public final class RixsClientMod {
    private static RixsCore core;

    private RixsClientMod() {}

    /** Núcleo do client (nulo até o jogo terminar de iniciar). */
    public static RixsCore core() {
        return core;
    }

    public static void init() {
        if (core != null) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        File config = new File(new File(mc.runDirectory, "config"), "rixsclient");
        McGame game = new McGame();
        core =
                new RixsCore(
                        game,
                        config.toPath(),
                        ui -> MinecraftClient.getInstance().setScreen(new RixsScreen(core, ui)));
        core.startIpc(
                System.getenv("RIXSCLIENT_IPC_PATH"),
                System.getenv("RIXSCLIENT_IPC_SECRET"),
                ModVersion.get(),
                "1.8.9");
    }
}
