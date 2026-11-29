package dev.rixsclient.common;

/** Identidade do Rixs Client dentro do jogo. */
public final class RixsClientInfo {
    /** Nome exibido ao jogador. */
    public static final String NAME = "Rixs Client";

    /** Identificador técnico (pasta {@code config/rixsclient}, logs, IPC). */
    public static final String ID = "rixsclient";

    /** Slogan exibido no menu principal. */
    public static final String SLOGAN_KEY = "app.slogan";

    private RixsClientInfo() {}

    /** Pasta de configuração relativa à pasta do jogo. */
    public static String configDirectory() {
        return "config/" + ID;
    }
}
