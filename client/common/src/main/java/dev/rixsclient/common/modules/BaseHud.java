package dev.rixsclient.common.modules;

import dev.rixsclient.common.hud.HudElement;
import dev.rixsclient.common.hud.HudPosition;

/** Base para elementos de HUD com desenho próprio. */
abstract class BaseHud implements HudElement {
    private final String id;
    private final HudPosition def;
    private final HudPosition pos;

    BaseHud(String id, HudPosition def) {
        this.id = id;
        this.def = def;
        this.pos = def.copy();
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
}
