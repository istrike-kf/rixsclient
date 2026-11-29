package dev.rixsclient.common.hud;

import com.google.gson.JsonObject;

/**
 * Posição de um elemento do HUD: âncora + deslocamento (em pixels da GUI) + escala própria. O
 * deslocamento é medido a partir do ponto da âncora até o ponto equivalente do elemento.
 */
public final class HudPosition {
    public Anchor anchor;
    public double offsetX;
    public double offsetY;
    public double scale;

    public HudPosition(Anchor anchor, double offsetX, double offsetY, double scale) {
        this.anchor = anchor;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.scale = scale;
    }

    public HudPosition copy() {
        return new HudPosition(anchor, offsetX, offsetY, scale);
    }

    /** Canto superior esquerdo na tela para um elemento de {@code w}×{@code h} (já escalado). */
    public double x(double screenW, double w) {
        return anchor.col * (screenW - w) / 2 + offsetX;
    }

    public double y(double screenH, double h) {
        return anchor.row * (screenH - h) / 2 + offsetY;
    }

    /** Muda a âncora mantendo o elemento no mesmo lugar da tela. */
    public void reanchor(Anchor next, double screenW, double screenH, double w, double h) {
        double x = x(screenW, w);
        double y = y(screenH, h);
        anchor = next;
        offsetX = x - next.col * (screenW - w) / 2;
        offsetY = y - next.row * (screenH - h) / 2;
    }

    /** Coloca o elemento na posição absoluta (x, y), mantendo a âncora. */
    public void moveTo(double x, double y, double screenW, double screenH, double w, double h) {
        offsetX = x - anchor.col * (screenW - w) / 2;
        offsetY = y - anchor.row * (screenH - h) / 2;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("anchor", anchor.name());
        o.addProperty("x", offsetX);
        o.addProperty("y", offsetY);
        o.addProperty("scale", scale);
        return o;
    }

    public static HudPosition fromJson(JsonObject o, HudPosition fallback) {
        try {
            Anchor a = Anchor.valueOf(o.get("anchor").getAsString());
            double s = o.get("scale").getAsDouble();
            return new HudPosition(
                    a,
                    o.get("x").getAsDouble(),
                    o.get("y").getAsDouble(),
                    Math.max(0.5, Math.min(2.0, s)));
        } catch (RuntimeException e) {
            return fallback.copy();
        }
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof HudPosition)) {
            return false;
        }
        HudPosition p = (HudPosition) other;
        return anchor == p.anchor
                && Double.compare(offsetX, p.offsetX) == 0
                && Double.compare(offsetY, p.offsetY) == 0
                && Double.compare(scale, p.scale) == 0;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(anchor, offsetX, offsetY, scale);
    }
}
