package dev.rixsclient.common.module;

/** Categorias do menu de mods. */
public enum Category {
    HUD,
    PVP,
    MOVEMENT,
    CAMERA,
    VISUAL,
    PERFORMANCE,
    UTILITY;

    public String key() {
        return "category." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
