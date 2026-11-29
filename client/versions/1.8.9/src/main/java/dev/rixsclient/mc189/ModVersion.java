package dev.rixsclient.mc189;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/** Versão do mod (gravada no jar pelo build). */
public final class ModVersion {
    private static String cached;

    private ModVersion() {}

    public static String get() {
        if (cached == null) {
            cached = "dev";
            try (InputStream in =
                    ModVersion.class.getResourceAsStream("/assets/rixsclient/version.txt")) {
                if (in != null) {
                    try (Scanner s = new Scanner(in, StandardCharsets.UTF_8.name())) {
                        cached = s.hasNextLine() ? s.nextLine().trim() : "dev";
                    }
                }
            } catch (Exception ignored) {
                // sem versão: "dev"
            }
        }
        return cached;
    }

    /** O OptiFine está carregado neste jogo? */
    public static boolean optifine() {
        try {
            Class.forName("Config", false, ModVersion.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
