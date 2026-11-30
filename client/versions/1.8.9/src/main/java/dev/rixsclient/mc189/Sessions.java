package dev.rixsclient.mc189;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Session;

/** Troca a sessão do jogo por uma conta offline (sem reiniciar). */
public final class Sessions {
    private Sessions() {}

    /** UUID offline padrão do Minecraft ("OfflinePlayer:" + nick), sem traços. */
    public static String offlineUuid(String nick) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8))
                .toString()
                .replace("-", "");
    }

    public static void switchTo(String nick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Session session = new Session(nick, offlineUuid(nick), "0", "legacy");
        try {
            for (Field f : MinecraftClient.class.getDeclaredFields()) {
                if (f.getType() == Session.class) {
                    f.setAccessible(true);
                    f.set(mc, session);
                    return;
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("não foi possível trocar a conta", e);
        }
    }
}
