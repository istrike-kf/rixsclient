package dev.rixsclient.common.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;

class ServerRulesTest {
    private static final String JSON =
            "{\"schemaVersion\":1,\"updated\":\"2026-11-29\",\"servers\":["
                    + "{\"name\":\"A\",\"hosts\":[\"play.a.com\",\"*.b.net\"],\"disabledModules\":[\"zoom\",\"fullbright\"]},"
                    + "{\"name\":\"quebrada\"}]}";

    @Test
    void matchesHostsWithPortsAndWildcards() {
        ServerRules r = ServerRules.parse(JSON);
        assertNotNull(r.match("play.a.com"));
        assertNotNull(r.match("PLAY.A.COM:25565"));
        assertNotNull(r.match("mc.b.net"));
        assertNotNull(r.match("b.net"));
        assertNull(r.match("evilb.net"));
        assertNull(r.match("a.com"));
        assertNull(r.match(null));
        assertEquals("zoom", r.match("play.a.com").disabledModules.get(0));
    }

    @Test
    void bundledFileFromSharedIsValid() throws Exception {
        String text =
                new String(
                        Files.readAllBytes(
                                Paths.get("../../shared/server-rules/server-rules.json")),
                        StandardCharsets.UTF_8);
        assertTrue(ServerRules.parse(text).match("play.exemplo.com") != null);
    }

    @Test
    void ipcMessages() {
        assertEquals(4321, IpcClient.parsePort("tcp://127.0.0.1:4321"));
        assertEquals(-1, IpcClient.parsePort("tcp://10.0.0.1:4321"));
        assertEquals(-1, IpcClient.parsePort("tcp://127.0.0.1:abc"));
        assertEquals(-1, IpcClient.parsePort(null));
        JsonObject hello =
                new JsonParser().parse(IpcClient.hello("ab", "0.1.0", "1.8.9")).getAsJsonObject();
        assertEquals("hello", hello.get("type").getAsString());
        assertEquals(1, hello.get("v").getAsInt());
        JsonObject st =
                new JsonParser().parse(IpcClient.status("server", "mc.x.com")).getAsJsonObject();
        assertEquals("mc.x.com", st.get("server").getAsString());
    }
}
