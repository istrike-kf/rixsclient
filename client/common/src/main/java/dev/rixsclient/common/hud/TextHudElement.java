package dev.rixsclient.common.hud;

import dev.rixsclient.render.Renderer2D;
import java.util.List;
import java.util.function.Supplier;

/** Elemento de HUD de texto (uma ou mais linhas), com o estilo global do HUD. */
public class TextHudElement implements HudElement {
    private final String id;
    private final HudPosition def;
    private final HudPosition pos;
    private final Supplier<List<String>> lines;
    private final Supplier<List<String>> preview;
    private final Supplier<HudStyle> style;
    private final Supplier<Boolean> visible;

    public TextHudElement(
            String id,
            HudPosition def,
            Supplier<HudStyle> style,
            Supplier<List<String>> lines,
            Supplier<List<String>> preview,
            Supplier<Boolean> visible) {
        this.id = id;
        this.def = def;
        this.pos = def.copy();
        this.style = style;
        this.lines = lines;
        this.preview = preview;
        this.visible = visible;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public HudPosition position() {
        return pos;
    }

    @Override
    public HudPosition defaultPosition() {
        return def;
    }

    @Override
    public boolean visible() {
        return visible.get();
    }

    private List<String> current(boolean editing) {
        List<String> l = lines.get();
        return (l == null || l.isEmpty()) && editing ? preview.get() : l;
    }

    private static final int PAD = 4;

    @Override
    public double width(Renderer2D r) {
        float max = 0;
        for (String s : current(true)) {
            max = Math.max(max, r.textWidth(s));
        }
        return Math.max(max + PAD * 2, 24);
    }

    @Override
    public double height(Renderer2D r) {
        int n = Math.max(1, current(true).size());
        return n * (r.fontHeight() + 2) - 2 + PAD * 2;
    }

    @Override
    public void render(Renderer2D r, boolean editing) {
        List<String> l = current(editing);
        if (l == null || l.isEmpty()) {
            return;
        }
        HudStyle s = style.get();
        float w = (float) width(r);
        float h = (float) height(r);
        if (s.background()) {
            r.fillRoundedRect(0, 0, w, h, s.rounded() ? 3 : 0, s.backgroundColor());
        }
        float y = PAD;
        long now = System.currentTimeMillis();
        for (String line : l) {
            r.drawText(line, PAD, y, s.textColor(now, 0), s.shadow());
            y += r.fontHeight() + 2;
        }
    }
}
