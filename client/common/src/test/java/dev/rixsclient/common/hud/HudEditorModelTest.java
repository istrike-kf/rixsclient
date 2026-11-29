package dev.rixsclient.common.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HudEditorModelTest {
    private final Map<String, HudPosition> positions = new HashMap<>();

    private HudEditorModel model() {
        positions.put("a", new HudPosition(Anchor.TOP_LEFT, 10, 10, 1));
        positions.put("b", new HudPosition(Anchor.TOP_LEFT, 100, 50, 1));
        return new HudEditorModel(positions, 400, 300);
    }

    @Test
    void snapsToEdgesGridAndOtherElements() {
        HudEditorModel m = model();
        HudEditorModel.Box a = new HudEditorModel.Box("a", 10, 10, 40, 10);
        HudEditorModel.Box b = new HudEditorModel.Box("b", 100, 50, 30, 10);
        m.drag(a, 2.5, 3, Arrays.asList(a, b));
        assertEquals(0, a.x);
        assertEquals(0, a.y);
        assertFalse(m.guides().isEmpty());
        // Encosta no "b": alinha a borda esquerda.
        m.drag(a, 101.5, 151, Arrays.asList(a, b));
        assertEquals(100, a.x);
        // Longe de tudo: grade de 4 px.
        m.drag(a, 201, 201, Arrays.asList(a, b));
        assertEquals(200, a.x);
        assertEquals(200, a.y);
        // Nunca sai da tela.
        m.drag(a, 999, -50, Arrays.asList(a, b));
        assertEquals(360, a.x);
        assertEquals(0, a.y);
        assertEquals(Anchor.TOP_RIGHT, positions.get("a").anchor);
    }

    @Test
    void anchorKeepsPlaceWhenResolutionChanges() {
        HudPosition p = new HudPosition(Anchor.TOP_LEFT, 0, 0, 1);
        p.moveTo(380, 280, 400, 300, 20, 20);
        p.reanchor(Anchor.BOTTOM_RIGHT, 400, 300, 20, 20);
        assertEquals(0, p.offsetX, 1e-9);
        assertEquals(0, p.offsetY, 1e-9);
        // Em outra resolução, continua grudado no canto.
        assertEquals(780, p.x(800, 20), 1e-9);
        assertEquals(580, p.y(600, 20), 1e-9);
    }

    @Test
    void undoRedoAndScale() {
        HudEditorModel m = model();
        HudEditorModel.Box a = new HudEditorModel.Box("a", 10, 10, 40, 10);
        m.beginChange();
        m.drag(a, 200, 200, Arrays.asList(a));
        m.beginChange();
        m.scale("a", 5);
        assertEquals(2.0, positions.get("a").scale);
        m.undo();
        assertEquals(1.0, positions.get("a").scale);
        m.undo();
        assertEquals(10, positions.get("a").offsetX);
        assertTrue(m.canRedo());
        m.redo();
        assertEquals(200, positions.get("a").x(400, 40), 1e-9);
        m.reset("a", new HudPosition(Anchor.CENTER, 0, 0, 1));
        assertEquals(Anchor.CENTER, positions.get("a").anchor);
    }
}
