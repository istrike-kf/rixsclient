package dev.rixsclient.common.modules;

import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.hud.TextHudElement;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/** Módulo de HUD de texto simples (uma ou mais linhas). */
abstract class SimpleHud extends Module {
    SimpleHud(
            String id,
            String icon,
            ModuleContext ctx,
            Anchor anchor,
            double x,
            double y,
            boolean serverSensitive) {
        super(id, Category.HUD, icon, false, serverSensitive);
        hud(
                new TextHudElement(
                        id,
                        new HudPosition(anchor, x, y, 1),
                        ctx.style,
                        this::safeLines,
                        this::preview,
                        () -> game != null && visible()));
    }

    private List<String> safeLines() {
        return game == null ? Collections.<String>emptyList() : lines();
    }

    protected abstract List<String> lines();

    protected abstract List<String> preview();

    protected boolean visible() {
        return game.inWorld();
    }

    static List<String> one(String s) {
        return Collections.singletonList(s);
    }

    static <T> T or(Supplier<T> s, T fallback) {
        try {
            return s.get();
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
