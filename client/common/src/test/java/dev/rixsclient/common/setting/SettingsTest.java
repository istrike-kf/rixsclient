package dev.rixsclient.common.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

class SettingsTest {
    @Test
    void numberClampsAndSnapsToStep() {
        NumberSetting n = new NumberSetting("size", 5, 1, 15, 0.5, "px");
        n.set(99.0);
        assertEquals(15.0, n.get());
        n.set(3.3);
        assertEquals(3.5, n.get());
        n.setFraction(0.5);
        assertEquals(8.0, n.get());
        n.fromJson(new JsonPrimitive("lixo"));
        assertEquals(5.0, n.get());
    }

    @Test
    void modeCyclesAndRejectsUnknown() {
        ModeSetting m = new ModeSetting("style", "cross", "cross", "dot");
        m.cycle();
        assertEquals("dot", m.get());
        m.cycle();
        assertEquals("cross", m.get());
        m.fromJson(new JsonPrimitive("hacker"));
        assertEquals("cross", m.get());
    }

    @Test
    void colorRoundTripWithChroma() {
        ColorSetting c = new ColorSetting("c", 0xFFFFFFFF);
        c.set(0x80FF2E4D);
        c.setChroma(true);
        ColorSetting d = new ColorSetting("c", 0xFFFFFFFF);
        d.fromJson(c.toJson());
        assertEquals(0x80FF2E4D, d.get());
        assertTrue(d.chroma());
        assertEquals(0x80, d.argb(1000, 0) >>> 24);
        d.fromJson(new JsonParser().parse("{\"argb\":\"zz\"}"));
        assertEquals(0xFFFFFFFF, d.get());
        assertFalse(d.chroma());
    }

    @Test
    void groupAndListAndVisibility() {
        BooleanSetting a = new BooleanSetting("a", true);
        TextSetting t = new TextSetting("t", "x", 3);
        t.set("abcdef");
        assertEquals("abc", t.get());
        GroupSetting g = new GroupSetting("g", a, t);
        a.set(false);
        g.reset();
        assertTrue(a.get());
        assertEquals("x", t.get());
        ListSetting l = new ListSetting("l", java.util.Arrays.asList("flecha"));
        l.fromJson(new JsonParser().parse("[\"perola\", 1]"));
        assertEquals(java.util.Arrays.asList("perola", "1"), l.get());
        NumberSetting hidden = new NumberSetting("n", 1, 0, 2, 1, "");
        hidden.visibleWhen(a::on);
        assertTrue(hidden.isVisible());
        a.set(false);
        assertFalse(hidden.isVisible());
    }
}
