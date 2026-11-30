package dev.rixsclient.common.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rixsclient.common.FakeGame;
import dev.rixsclient.common.core.MinigamePacks;
import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.hud.HudStyle;
import dev.rixsclient.common.i18n.Lang;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.module.ModuleManager;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** Módulos do catálogo completo, pacotes de minigame e os limites de FPS do Desempenho. */
class CatalogTest {
    private final AtomicLong now = new AtomicLong(1_000_000);
    private final FakeGame game = new FakeGame();
    private final ModuleManager mm = new ModuleManager(game, now::get);
    private final ModuleContext ctx =
            new ModuleContext(
                    () -> Lang.of(Collections.<String, String>emptyMap()),
                    () -> HudStyle.DEFAULT,
                    now::get);

    private static MinigamePacks packs() throws Exception {
        return MinigamePacks.parse(
                new String(
                        Files.readAllBytes(
                                Paths.get("../../shared/minigame-packs/minigame-packs.json")),
                        StandardCharsets.UTF_8));
    }

    private <M extends Module> M reg(M m) {
        mm.register(m);
        m.setEnabled(true);
        return m;
    }

    @Test
    void chatStacksRepeatsAndAddsTime() {
        WorldModules.Chat chat = reg((WorldModules.Chat) WorldModules.create(ctx).get(0));
        WorldModules.Chat.Line a = chat.onMessage("oi");
        WorldModules.Chat.Line b = chat.onMessage("oi ");
        assertEquals(a.id, b.id, "a repetida substitui a linha anterior");
        assertEquals(" (x2)", b.suffix());
        assertTrue(a.prefix.matches("\\[\\d\\d:\\d\\d\\] "));
        WorldModules.Chat.Line c = chat.onMessage("tchau");
        assertNotEquals(a.id, c.id);
        assertEquals("", c.suffix());
    }

    @Test
    void perspectiveHoldsWhileKeyIsDown() {
        WorldModules.Perspective p = reg(new WorldModules.Perspective());
        mm.bus().post(new Events.KeyInput(33, true, false));
        assertEquals(1, game.perspectiveValue);
        mm.bus().post(new Events.KeyInput(33, false, false));
        assertEquals(0, game.perspectiveValue);
        mm.bus().post(new Events.KeyInput(33, true, true)); // em menu: nada
        assertEquals(0, game.perspectiveValue);
        assertTrue(p.isEnabled());
    }

    @Test
    void minigamePacksClassifyMessages() throws Exception {
        MinigamePacks.Pack g = packs().forServer("mc.qualquer.com.br");
        assertEquals("generic", g.id);
        assertEquals(MinigamePacks.Kind.KILL, g.classify("Ana foi morto por Kevinho.", "Kevinho"));
        assertEquals(
                MinigamePacks.Kind.FINAL_KILL,
                g.classify("Ana foi morto por Kevinho. FINAL KILL!", "Kevinho"));
        assertEquals(
                MinigamePacks.Kind.NONE, g.classify("Ana foi morto por Kevinhooo.", "Kevinho"));
        assertEquals(MinigamePacks.Kind.DEATH, g.classify("Kevinho foi morto por Ana.", "Kevinho"));
        assertEquals(
                MinigamePacks.Kind.BED,
                g.classify("A cama Azul foi destruída por Kevinho!", "Kevinho"));
        assertEquals(MinigamePacks.Kind.GAME_END, g.classify("Vencedor: Time Vermelho", "Kevinho"));
        assertEquals(MinigamePacks.Kind.NONE, g.classify("<Ana> oi", "Kevinho"));
        assertEquals("exemplo", packs().forServer("lobby.exemplo.com:25565").id);
    }

    @Test
    void trackerAndAutoGg() throws Exception {
        MinigamePacks packs = packs();
        MinigameModules.Tracker t =
                reg((MinigameModules.Tracker) MinigameModules.create(ctx, packs).get(0));
        MinigameModules.AutoGg gg =
                reg((MinigameModules.AutoGg) MinigameModules.create(ctx, packs).get(1));
        game.server = "mc.teste.com.br";
        mm.bus().post(new Events.ChatReceive("Ana foi morto por Kevinho. FINAL KILL!"));
        mm.bus().post(new Events.ChatReceive("Beto foi morto por Kevinho."));
        assertEquals(2, t.kills());
        assertEquals(1, t.finals());
        mm.bus().post(new Events.ChatReceive("Vencedor: Time Vermelho"));
        mm.bus().post(new Events.ChatReceive("Vencedor: Time Vermelho"));
        assertEquals(Collections.singletonList("gg"), game.sent, "uma vez só (anti-spam)");
        now.addAndGet(MinigameModules.AutoGg.COOLDOWN_MS);
        mm.bus().post(new Events.ChatReceive("Vencedor: Time Azul"));
        assertEquals(2, game.sent.size());
        mm.bus().post(new Events.WorldJoin("mc.teste.com.br"));
        assertEquals(0, t.kills());
        // Singleplayer: nunca manda nada.
        game.server = null;
        now.addAndGet(MinigameModules.AutoGg.COOLDOWN_MS);
        mm.bus().post(new Events.ChatReceive("Vencedor: Time Azul"));
        assertEquals(2, game.sent.size());
        assertTrue(gg.serverSensitive());
    }

    @Test
    void performanceCapsFpsInMenusAndWhenIdle() {
        PerformanceModule p = reg(new PerformanceModule(ctx));
        game.maxFpsValue = 144;
        game.inWorld = false;
        mm.bus().post(new Events.ClientTick(true));
        assertEquals(60, game.maxFpsValue, "menu");
        game.inWorld = true;
        mm.bus().post(new Events.ClientTick(true));
        assertEquals(144, game.maxFpsValue, "voltou ao jogo");
        now.addAndGet(PerformanceModule.AFK_MS);
        mm.bus().post(new Events.ClientTick(true));
        assertEquals(30, game.maxFpsValue, "parado 5 min");
        game.yaw = 90;
        mm.bus().post(new Events.ClientTick(true));
        assertEquals(144, game.maxFpsValue, "mexeu a câmera");
        assertTrue(p.entityCulling());
        assertTrue(p.textureAnimations());
        p.setEnabled(false);
        assertFalse(p.entityCulling());
    }

    @Test
    void cosmeticsHatsAndWings() {
        CosmeticsModule c = reg(new CosmeticsModule(ctx));
        assertNull(c.hat());
        c.setHat("cartola");
        c.setWings("anjo");
        c.setHat("inexistente");
        assertEquals("cartola", c.hat(), "valor inválido é ignorado");
        assertEquals("anjo", c.wings());
        assertEquals(8, CosmeticsModule.capeFrames("rixs-animada"));
        assertEquals(1, CosmeticsModule.capeFrames("rixs"));
    }

    @Test
    void turboAppliesAndRestoresVideo() {
        game.video.put("viewDistance", 12);
        game.video.put("particle", 0);
        game.video.put("fancyGraphics", 1);
        TurboModule t = reg(new TurboModule());
        assertEquals(6, game.video.get("viewDistance"));
        assertEquals(2, game.video.get("particle"));
        assertEquals(0, game.video.get("fancyGraphics"));
        assertEquals(24, t.blockEntityDistance());
        t.setEnabled(false);
        assertEquals(12, game.video.get("viewDistance"));
        assertEquals(0, game.video.get("particle"));
        assertEquals(1, game.video.get("fancyGraphics"));
        assertEquals(0, t.blockEntityDistance());
    }

    @Test
    void emotesPlayAndStopWhenMoving() {
        int[] opened = {0};
        EmoteModule e = reg(new EmoteModule(ctx, () -> opened[0]++));
        mm.bus().post(new Events.KeyInput(34, true, false));
        assertEquals(1, opened[0], "G abre a roda");
        e.play("dab");
        assertEquals("dab", e.current());
        assertEquals(2, game.perspectiveValue, "câmera de frente");
        for (String id : EmoteModule.EMOTES) {
            assertTrue(EmoteModule.pose(id, 1f, null) != null, id);
        }
        now.addAndGet(500);
        game.movement.add(dev.rixsclient.common.game.MovementKey.FORWARD);
        mm.bus().post(new Events.ClientTick(true));
        assertNull(e.current(), "andar para o emote");
        assertEquals(0, game.perspectiveValue, "câmera volta");
    }
}
