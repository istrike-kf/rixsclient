package dev.rixsclient.common.hud;

import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.module.ModuleManager;
import dev.rixsclient.render.Renderer2D;

/** Desenha todos os elementos de HUD dos módulos ligados, cada um na sua posição e escala. */
public final class HudRenderer {
    private HudRenderer() {}

    public static void renderAll(
            ModuleManager modules, Renderer2D r, float screenW, float screenH, boolean editing) {
        for (Module m : modules.all()) {
            if (!m.isEnabled()) {
                continue;
            }
            for (HudElement e : m.hudElements()) {
                if (!editing && !e.visible()) {
                    continue;
                }
                render(e, r, screenW, screenH, editing);
            }
        }
    }

    public static void render(
            HudElement e, Renderer2D r, float screenW, float screenH, boolean editing) {
        HudPosition p = e.position();
        double w = e.width(r) * p.scale;
        double h = e.height(r) * p.scale;
        r.push();
        r.translate((float) Math.round(p.x(screenW, w)), (float) Math.round(p.y(screenH, h)));
        r.scale((float) p.scale);
        e.render(r, editing);
        r.pop();
    }
}
