package dev.rixsclient.common.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.rixsclient.common.FakeGame;
import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.game.ItemInfo;
import dev.rixsclient.common.game.MovementKey;
import dev.rixsclient.common.hud.HudStyle;
import dev.rixsclient.common.i18n.Lang;
import dev.rixsclient.common.module.ModuleManager;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ModulesTest {
    private final AtomicLong now = new AtomicLong(0);
    private final FakeGame game = new FakeGame();
    private final ModuleManager mm = new ModuleManager(game, now::get);
    private final ModuleContext ctx =
            new ModuleContext(
                    () -> Lang.of(Collections.<String, String>emptyMap()),
                    () -> HudStyle.DEFAULT,
                    now::get);

    @Test
    void cpsCountsOnlyTheLastSecond() {
        CpsModule cps = new CpsModule(ctx);
        mm.register(cps);
        cps.setEnabled(true);
        for (int i = 0; i < 10; i++) {
            mm.bus().post(new Events.MouseInput(0, true, false));
            mm.bus().post(new Events.MouseInput(0, false, false));
            now.addAndGet(100);
        }
        mm.bus().post(new Events.MouseInput(1, true, false));
        mm.bus().post(new Events.MouseInput(0, true, true)); // clique em menu não conta
        assertEquals(10, cps.left().cps());
        assertEquals(1, cps.right().cps());
        now.addAndGet(1500);
        assertEquals(0, cps.left().cps());
    }

    @Test
    void toggleSprintHoldsKeyAndReleasesOnDisable() {
        ToggleSprintModule ts = new ToggleSprintModule(ctx);
        mm.register(ts);
        ts.setEnabled(true);
        game.sprintPhysical = true;
        mm.bus().post(new Events.ClientTick(true));
        game.sprintPhysical = false;
        mm.bus().post(new Events.ClientTick(true));
        assertTrue(ts.toggled());
        assertTrue(game.sprintKey);
        game.movement.add(MovementKey.SNEAK);
        mm.bus().post(new Events.ClientTick(true));
        assertFalse(game.sprintKey, "agachar solta a corrida");
        ts.setEnabled(false);
        assertFalse(game.sprintKey);
    }

    @Test
    void zoomOnlyWhileKeyHeld() {
        ZoomModule z = new ZoomModule(ctx);
        mm.register(z);
        z.setEnabled(true);
        Events.Fov fov = mm.bus().post(new Events.Fov(70));
        assertEquals(70, fov.fov, 0.01);
        game.keys.add(ZoomModule.KEY_C);
        for (int i = 0; i < 30; i++) {
            fov = mm.bus().post(new Events.Fov(70));
        }
        assertEquals(17.5, fov.fov, 0.1);
        Events.MouseScroll s = mm.bus().post(new Events.MouseScroll(1));
        assertTrue(s.isCancelled(), "a rodinha ajusta o zoom em vez de trocar o item");
        game.inGui = true;
        assertFalse(z.zooming());
    }

    @Test
    void helpers() {
        assertEquals("direction.south", CoordinatesModule.directionKey(0));
        assertEquals("direction.west", CoordinatesModule.directionKey(90));
        assertEquals("direction.north", CoordinatesModule.directionKey(-180));
        assertEquals("direction.east", CoordinatesModule.directionKey(-90));
        ItemInfo sword = new ItemInfo(null, "Espada", 1, 1500, 1561);
        assertEquals("61", ArmorStatusModule.label(sword, "number"));
        assertEquals("4%", ArmorStatusModule.label(sword, "percent"));
        assertEquals(0xFFFF5555, ArmorStatusModule.color(sword.durability()));
        assertEquals("", ArmorStatusModule.label(new ItemInfo(null, "Terra", 1, 0, 0), "number"));
        assertEquals("II", PotionStatusModule.roman(1));
        assertEquals(
                "1:35",
                new dev.rixsclient.common.game.EffectInfo("Força", 1, 20 * 95, 0).formattedTime());
        assertEquals("§a", PingModule.color(40));
        assertEquals("§c", PingModule.color(300));
        assertEquals("en-US", Lang.fromGameLanguage("en_GB"));
        assertEquals("es-ES", Lang.fromGameLanguage("es_MX"));
        assertEquals("pt-BR", Lang.fromGameLanguage("pt_PT"));
        assertEquals("pt-BR", Lang.fromGameLanguage("ja_JP"));
    }

    @Test
    void comboReachStopwatchFullbright() {
        java.util.List<dev.rixsclient.common.module.Module> extra = ExtraModules.create(ctx);
        for (dev.rixsclient.common.module.Module m : extra) {
            mm.register(m);
            m.setEnabled(true);
        }
        ExtraModules.Combo combo = (ExtraModules.Combo) mm.get("combo");
        ExtraModules.Reach reach = (ExtraModules.Reach) mm.get("reach");
        mm.bus().post(new Events.AttackEntity(2.5));
        mm.bus().post(new Events.AttackEntity(3.1));
        assertEquals(2, combo.combo());
        assertEquals(3.1, reach.last(), 1e-9);
        game.hurt = 5;
        mm.bus().post(new Events.ClientTick(true));
        assertEquals(0, combo.combo());

        ExtraModules.Stopwatch sw = (ExtraModules.Stopwatch) mm.get("stopwatch");
        sw.press();
        now.addAndGet(1500);
        sw.press();
        now.addAndGet(5000);
        assertEquals(1500, sw.millis());
        sw.press();
        assertEquals(0, sw.millis());

        assertEquals(10f, game.gammaValue, 0.001);
        mm.get("fullbright").setEnabled(false);
        assertEquals(0.5f, game.gammaValue, 0.001);
        assertEquals(90, ExtraModules.Compass.degrees(-270));
    }
}
