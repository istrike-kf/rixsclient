package dev.rixsclient.common.ui;

/** Cores da RixsUI, tiradas dos tokens de design compartilhados com o launcher. */
public final class Theme {
    private Theme() {}

    public static final int BG = 0xE6000000 | (DesignTokens.Dark.BG & 0xFFFFFF);
    public static final int SURFACE = DesignTokens.Dark.SURFACE1;
    public static final int SURFACE2 = DesignTokens.Dark.SURFACE2;
    public static final int SURFACE3 = DesignTokens.Dark.SURFACE3;
    public static final int BORDER = DesignTokens.Dark.BORDER;
    public static final int TEXT = DesignTokens.Dark.TEXT;
    public static final int MUTED = DesignTokens.Dark.TEXT_SECONDARY;
    public static final int ACCENT = DesignTokens.Accent.RIXS;
    public static final int ACCENT_STRONG = DesignTokens.Accent.RIXS_STRONG;
    public static final int SUCCESS = DesignTokens.Dark.SUCCESS;
    public static final int WARNING = DesignTokens.Dark.WARNING;
    public static final int ERROR = DesignTokens.Dark.ERROR;

    /** Mesma cor com outra opacidade (0 a 255). */
    public static int alpha(int argb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0xFFFFFF);
    }
}
