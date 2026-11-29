package dev.rixsclient.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RixsClientInfoTest {
    @Test
    void configDirectoryUsesTechnicalId() {
        assertEquals("config/rixsclient", RixsClientInfo.configDirectory());
    }
}
