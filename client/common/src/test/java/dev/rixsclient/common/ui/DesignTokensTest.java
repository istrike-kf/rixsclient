package dev.rixsclient.common.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DesignTokensTest {
    @Test
    void colorsAreOpaqueArgb() {
        assertEquals(0xFF, DesignTokens.Dark.BG >>> 24);
        assertEquals(0xFF, DesignTokens.Accent.RIXS >>> 24);
    }

    @Test
    void defaultAccentIsRixsRed() {
        assertEquals(0xFFFF2E4D, DesignTokens.Accent.RIXS);
    }
}
