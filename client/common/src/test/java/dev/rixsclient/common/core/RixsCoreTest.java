package dev.rixsclient.common.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rixsclient.common.FakeGame;
import dev.rixsclient.common.event.Events;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Liga o núcleo inteiro, como o jogo faz, e confere que tudo está conectado. */
class RixsCoreTest {
    @TempDir Path dir;

    @Test
    void everythingIsWired() throws Exception {
        Files.write(
                dir.resolve("launcher.json"),
                "{\"cape\":\"brasa\"}".getBytes(StandardCharsets.UTF_8));
        FakeGame game = new FakeGame();
        RixsCore core = new RixsCore(game, dir, s -> {});
        assertEquals(48, core.modules().all().size());
        assertTrue(core.modules().get("performance").isEnabled());
        assertEquals("brasa", core.cosmetics().cape());
        assertTrue(core.customMainMenu());

        // Regras por servidor: entra num servidor da lista, o Zoom é bloqueado; sai, volta.
        assertTrue(core.modules().get("zoom").isEnabled());
        game.server = "play.teste.com:25565";
        core.modules().bus().post(new Events.ClientTick(true));
        assertFalse(core.modules().get("zoom").isEnabled());
        assertTrue(core.isBlocked("zoom"));
        assertFalse(core.isBlocked("fps"), "módulos não sensíveis nunca são bloqueados");
        assertEquals(1, game.notifications.size(), "avisa o jogador uma vez");
        // Salvar com o módulo bloqueado guarda a escolha do jogador (ligado).
        core.save();
        String saved =
                new String(
                        Files.readAllBytes(dir.resolve("profiles/PvP.json")),
                        StandardCharsets.UTF_8);
        assertTrue(saved.replaceAll("\\s", "").contains("\"zoom\":{\"enabled\":true"));
        assertFalse(core.modules().get("zoom").isEnabled());
        game.server = null;
        core.modules().bus().post(new Events.ClientTick(true));
        assertTrue(core.modules().get("zoom").isEnabled());
        assertFalse(core.isBlocked("zoom"));

        // /rixsbench é tratado pelo client.
        assertTrue(core.modules().bus().post(new Events.ChatSend("/rixsbench")).isCancelled());
        assertFalse(core.modules().bus().post(new Events.ChatSend("oi")).isCancelled());
    }
}
