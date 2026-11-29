package dev.rixsclient.common.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rixsclient.common.FakeGame;
import dev.rixsclient.common.event.Events;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ModuleManagerTest {
    static final class Crashy extends Module {
        int ticks;

        Crashy() {
            super("crashy", Category.UTILITY, "x", true, false);
        }

        @Override
        protected void onSubscribe() {
            on(
                    Events.ClientTick.class,
                    e -> {
                        ticks++;
                        throw new RuntimeException("falha " + ticks);
                    });
        }
    }

    @Test
    void disablesModuleAfterThreeErrorsInTenSeconds() {
        AtomicLong now = new AtomicLong(0);
        FakeGame game = new FakeGame();
        ModuleManager mm = new ModuleManager(game, now::get);
        Crashy c = new Crashy();
        mm.register(c);
        c.setEnabled(true);
        mm.bus().post(new Events.ClientTick(true));
        now.addAndGet(11_000); // fora da janela de 10 s: o primeiro erro já não conta
        mm.bus().post(new Events.ClientTick(true));
        mm.bus().post(new Events.ClientTick(true));
        assertTrue(c.isEnabled());
        mm.bus().post(new Events.ClientTick(true));
        assertFalse(c.isEnabled());
        assertEquals(java.util.Collections.singletonList("crashy"), mm.autoDisabled());
        // Desligado: os ouvintes saíram do barramento.
        mm.bus().post(new Events.ClientTick(true));
        assertEquals(4, c.ticks);
        assertEquals(4, game.logs.stream().filter(l -> l.startsWith("ERROR")).count());
    }

    @Test
    void toggleKeyFlipsModuleOnlyOutsideGuis() {
        ModuleManager mm = new ModuleManager(new FakeGame(), System::currentTimeMillis);
        Crashy c = new Crashy();
        mm.register(c);
        c.toggleKey().set(30);
        mm.bus().post(new Events.KeyInput(30, true, true));
        assertFalse(c.isEnabled());
        mm.bus().post(new Events.KeyInput(30, true, false));
        assertTrue(c.isEnabled());
        mm.bus().post(new Events.KeyInput(30, false, false));
        assertTrue(c.isEnabled());
    }
}
