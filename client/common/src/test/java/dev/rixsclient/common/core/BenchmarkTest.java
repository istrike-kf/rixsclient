package dev.rixsclient.common.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rixsclient.common.FakeGame;
import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.hud.HudStyle;
import dev.rixsclient.common.i18n.Lang;
import dev.rixsclient.common.module.ModuleManager;
import dev.rixsclient.common.modules.ModuleContext;
import dev.rixsclient.common.modules.PerformanceModule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BenchmarkTest {
    @TempDir Path dir;

    @Test
    void computesAverageAndLows() {
        List<Long> f = new ArrayList<>();
        for (int i = 0; i < 990; i++) {
            f.add(10_000_000L); // 10 ms = 100 FPS
        }
        for (int i = 0; i < 10; i++) {
            f.add(50_000_000L); // 50 ms = 20 FPS (travadas)
        }
        Benchmark.Result r = Benchmark.compute(f);
        assertEquals(1000, r.frames);
        assertEquals(1000 / 10.4, r.avgFps, 0.1);
        assertEquals(20, r.low1, 0.01);
        assertEquals(20, r.low01, 0.01);
    }

    @Test
    void runsSixtySecondsOnlyInSingleplayerAndSaves() throws Exception {
        FakeGame game = new FakeGame();
        AtomicLong nanos = new AtomicLong(0);
        Benchmark b =
                new Benchmark(
                        game,
                        dir,
                        nanos::get,
                        () -> Lang.of(Collections.<String, String>emptyMap()));
        game.single = false;
        Events.ChatSend cmd = new Events.ChatSend("/rixsbench");
        assertTrue(b.onChat(cmd));
        assertTrue(cmd.isCancelled(), "o comando nunca vai para o servidor");
        assertFalse(b.running());
        game.single = true;
        b.onChat(new Events.ChatSend("/rixsbench"));
        assertTrue(b.running());
        for (int i = 0; i < 3700; i++) {
            nanos.addAndGet(16_666_667L);
            b.onFrame();
        }
        assertFalse(b.running());
        assertTrue(game.yaw > 300, "a câmera deu a volta");
        assertEquals(1, Files.list(dir).count());
        assertFalse(b.onChat(new Events.ChatSend("oi")));
    }

    @Test
    void performanceModuleLimitsParticlesAndUnfocusedFps() {
        FakeGame game = new FakeGame();
        AtomicLong now = new AtomicLong(5000);
        ModuleManager mm = new ModuleManager(game, now::get);
        PerformanceModule p =
                new PerformanceModule(
                        new ModuleContext(
                                () -> Lang.of(Collections.<String, String>emptyMap()),
                                () -> HudStyle.DEFAULT,
                                now::get));
        mm.register(p);
        p.setEnabled(true);
        int allowed = 0;
        for (int i = 0; i < 1000; i++) {
            if (!mm.bus().post(new Events.SpawnParticle()).isCancelled()) {
                allowed++;
            }
        }
        assertEquals(400, allowed);
        now.addAndGet(1000);
        assertFalse(mm.bus().post(new Events.SpawnParticle()).isCancelled());
        game.focused = false;
        mm.bus().post(new Events.ClientTick(true));
        assertEquals(15, game.maxFpsValue);
        game.focused = true;
        mm.bus().post(new Events.ClientTick(true));
        assertEquals(120, game.maxFpsValue);
    }
}
