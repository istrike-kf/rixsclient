package dev.rixsclient.mc189;

import net.fabricmc.loader.api.FabricLoader;

/** Versão do mod para mostrar no menu. */
public final class FabricVersion {
    private FabricVersion() {}

    public static String get() {
        return FabricLoader.getInstance()
                .getModContainer("rixsclient")
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("dev");
    }
}
