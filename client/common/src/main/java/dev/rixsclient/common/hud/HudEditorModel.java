package dev.rixsclient.common.hud;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A lógica do editor de HUD, sem desenho: arrastar, encaixar (grade, bordas, centro e outros
 * elementos), âncora automática, escala e desfazer/refazer. Testável sem o jogo.
 */
public final class HudEditorModel {
    /** Retângulo de um elemento na tela (já escalado). */
    public static final class Box {
        public final String id;
        public double x;
        public double y;
        public final double w;
        public final double h;

        public Box(String id, double x, double y, double w, double h) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    /** Linha-guia mostrada enquanto arrasta. */
    public static final class Guide {
        public final boolean vertical;
        public final double at;

        Guide(boolean vertical, double at) {
            this.vertical = vertical;
            this.at = at;
        }
    }

    public static final double SNAP = 4;
    public static final double GRID = 4;

    private final Deque<Map<String, HudPosition>> undo = new ArrayDeque<>();
    private final Deque<Map<String, HudPosition>> redo = new ArrayDeque<>();
    private final Map<String, HudPosition> positions;
    private final double screenW;
    private final double screenH;
    private final List<Guide> guides = new ArrayList<>();
    private boolean snapping = true;

    public HudEditorModel(Map<String, HudPosition> positions, double screenW, double screenH) {
        this.positions = positions;
        this.screenW = screenW;
        this.screenH = screenH;
    }

    public void setSnapping(boolean snapping) {
        this.snapping = snapping;
    }

    public List<Guide> guides() {
        return guides;
    }

    private Map<String, HudPosition> snapshot() {
        Map<String, HudPosition> copy = new HashMap<>();
        for (Map.Entry<String, HudPosition> e : positions.entrySet()) {
            copy.put(e.getKey(), e.getValue().copy());
        }
        return copy;
    }

    private void restore(Map<String, HudPosition> state) {
        for (Map.Entry<String, HudPosition> e : state.entrySet()) {
            HudPosition p = positions.get(e.getKey());
            if (p != null) {
                HudPosition s = e.getValue();
                p.anchor = s.anchor;
                p.offsetX = s.offsetX;
                p.offsetY = s.offsetY;
                p.scale = s.scale;
            }
        }
    }

    /** Chame no começo de cada ação (arrastar, escalar, resetar) para poder desfazer. */
    public void beginChange() {
        undo.push(snapshot());
        if (undo.size() > 100) {
            undo.removeLast();
        }
        redo.clear();
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void undo() {
        if (!undo.isEmpty()) {
            redo.push(snapshot());
            restore(undo.pop());
        }
    }

    public void redo() {
        if (!redo.isEmpty()) {
            undo.push(snapshot());
            restore(redo.pop());
        }
    }

    /**
     * Move o elemento para (x, y) desejado, encaixando em bordas, centro, grade e nos outros
     * elementos, mantendo-o dentro da tela e escolhendo a âncora mais próxima.
     */
    public void drag(Box moving, double x, double y, List<Box> others) {
        guides.clear();
        double nx = x;
        double ny = y;
        if (snapping) {
            List<double[]> xs = new ArrayList<>();
            List<double[]> ys = new ArrayList<>();
            // {alvo, deslocamento a somar}
            xs.add(new double[] {0, 0});
            xs.add(new double[] {screenW - moving.w, screenW});
            xs.add(new double[] {(screenW - moving.w) / 2, screenW / 2});
            ys.add(new double[] {0, 0});
            ys.add(new double[] {screenH - moving.h, screenH});
            ys.add(new double[] {(screenH - moving.h) / 2, screenH / 2});
            for (Box o : others) {
                if (o.id.equals(moving.id)) {
                    continue;
                }
                xs.add(new double[] {o.x, o.x});
                xs.add(new double[] {o.x + o.w - moving.w, o.x + o.w});
                xs.add(new double[] {o.x + o.w + 2, o.x + o.w});
                xs.add(new double[] {o.x - moving.w - 2, o.x});
                ys.add(new double[] {o.y, o.y});
                ys.add(new double[] {o.y + o.h - moving.h, o.y + o.h});
                ys.add(new double[] {o.y + o.h + 2, o.y + o.h});
                ys.add(new double[] {o.y - moving.h - 2, o.y});
            }
            double[] bx = closest(xs, x);
            double[] by = closest(ys, y);
            if (bx != null) {
                nx = bx[0];
                guides.add(new Guide(true, bx[1]));
            } else {
                nx = Math.round(x / GRID) * GRID;
            }
            if (by != null) {
                ny = by[0];
                guides.add(new Guide(false, by[1]));
            } else {
                ny = Math.round(y / GRID) * GRID;
            }
        }
        nx = Math.max(0, Math.min(screenW - moving.w, nx));
        ny = Math.max(0, Math.min(screenH - moving.h, ny));
        moving.x = nx;
        moving.y = ny;
        HudPosition p = positions.get(moving.id);
        Anchor a = Anchor.nearest(nx + moving.w / 2, ny + moving.h / 2, screenW, screenH);
        p.anchor = a;
        p.moveTo(nx, ny, screenW, screenH, moving.w, moving.h);
    }

    private static double[] closest(List<double[]> candidates, double value) {
        double[] best = null;
        double bestDist = SNAP + 1e-9;
        for (double[] c : candidates) {
            double d = Math.abs(c[0] - value);
            if (d <= bestDist) {
                bestDist = d;
                best = c;
            }
        }
        return best;
    }

    /** Muda a escala (0.5 a 2.0) de um elemento. */
    public void scale(String id, double delta) {
        HudPosition p = positions.get(id);
        p.scale = Math.round(Math.max(0.5, Math.min(2.0, p.scale + delta)) * 20) / 20.0;
    }

    /** Volta um elemento para a posição de fábrica. */
    public void reset(String id, HudPosition def) {
        HudPosition p = positions.get(id);
        p.anchor = def.anchor;
        p.offsetX = def.offsetX;
        p.offsetY = def.offsetY;
        p.scale = def.scale;
    }
}
