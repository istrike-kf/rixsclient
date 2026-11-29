package dev.rixsclient.common.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.rixsclient.common.FakeGame;
import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudStyle;
import dev.rixsclient.common.i18n.Lang;
import dev.rixsclient.common.module.ModuleManager;
import dev.rixsclient.common.modules.CrosshairModule;
import dev.rixsclient.common.modules.FpsModule;
import dev.rixsclient.common.modules.ModuleContext;
import dev.rixsclient.common.setting.ModeSetting;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigManagerTest {
    @TempDir Path dir;

    private ModuleManager modules() {
        ModuleManager mm = new ModuleManager(new FakeGame(), System::currentTimeMillis);
        ModuleContext ctx =
                new ModuleContext(
                        () -> Lang.of(Collections.<String, String>emptyMap()),
                        () -> HudStyle.DEFAULT,
                        System::currentTimeMillis);
        mm.register(new FpsModule(ctx));
        mm.register(new CrosshairModule(ctx));
        return mm;
    }

    private static ModeSetting style(ModuleManager mm) {
        return (ModeSetting) mm.get("crosshair").settings().get(0);
    }

    @Test
    void savesAndLoadsEverything() throws Exception {
        ModuleManager a = modules();
        ConfigManager ca = new ConfigManager(dir, a);
        ca.load();
        assertTrue(a.get("fps").isEnabled(), "FPS vem ligado por padrão");
        assertFalse(a.get("crosshair").isEnabled());
        a.get("crosshair").setEnabled(true);
        style(a).set("dot");
        a.get("fps").hudElements().get(0).position().anchor = Anchor.BOTTOM_RIGHT;
        a.get("fps").hudElements().get(0).position().offsetX = -10;
        ca.save();

        ModuleManager b = modules();
        new ConfigManager(dir, b).load();
        assertTrue(b.get("crosshair").isEnabled());
        assertEquals("dot", style(b).get());
        assertEquals(Anchor.BOTTOM_RIGHT, b.get("fps").hudElements().get(0).position().anchor);
        assertEquals(-10, b.get("fps").hudElements().get(0).position().offsetX);
        assertTrue(Files.isRegularFile(dir.resolve("profiles/PvP.json")));
    }

    @Test
    void keepsOnlyFiveBackupsAndRecoversFromCorruption() throws Exception {
        ModuleManager a = modules();
        ConfigManager c = new ConfigManager(dir, a);
        c.load();
        for (int i = 0; i < 8; i++) {
            style(a).set(i % 2 == 0 ? "dot" : "circle");
            c.save();
        }
        assertEquals(5, c.backups("PvP").size());
        // Arquivo corrompido: volta pelo backup mais recente.
        Files.write(
                dir.resolve("profiles/PvP.json"), "{ quebrado".getBytes(StandardCharsets.UTF_8));
        ModuleManager b = modules();
        new ConfigManager(dir, b).load();
        assertEquals("dot", style(b).get());
    }

    @Test
    void exportAndImportCode() throws Exception {
        ModuleManager a = modules();
        ConfigManager ca = new ConfigManager(dir, a);
        ca.load();
        style(a).set("circle");
        a.get("crosshair").setEnabled(true);
        String code = ca.exportCode();
        assertTrue(code.startsWith("RIXS1:"));
        assertTrue(code.length() < 1500, "o código precisa caber numa mensagem do Discord");

        ModuleManager b = modules();
        ConfigManager cb = new ConfigManager(dir.resolve("outro"), b);
        cb.load();
        cb.importCode("  " + code + "\n");
        assertEquals("circle", style(b).get());
        assertTrue(b.get("crosshair").isEnabled());
        assertThrows(IllegalArgumentException.class, () -> cb.importCode("RIXS1:@@@"));
        assertThrows(IllegalArgumentException.class, () -> cb.importCode("qualquer coisa"));
    }

    @Test
    void profilesAndMigrations() throws Exception {
        ModuleManager a = modules();
        ConfigManager c = new ConfigManager(dir, a);
        c.load();
        style(a).set("dot");
        c.switchProfile("Gravação!!");
        assertEquals("Gravacao", c.activeProfile());
        style(a).set("tshape");
        c.save();
        c.switchProfile("PvP");
        assertEquals("dot", style(a).get());
        assertEquals(java.util.Arrays.asList("Gravacao", "PvP"), c.profiles());
        JsonObject old = new JsonObject();
        assertEquals(1, ConfigManager.migrate(old).get("schemaVersion").getAsInt());
        JsonObject future = new JsonObject();
        future.addProperty("schemaVersion", 99);
        assertThrows(IllegalArgumentException.class, () -> ConfigManager.migrate(future));
        assertEquals("PvP", ConfigManager.safeName("../../"));
    }
}
