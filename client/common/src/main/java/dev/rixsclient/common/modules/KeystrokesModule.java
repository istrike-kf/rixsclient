package dev.rixsclient.common.modules;

import dev.rixsclient.common.game.MovementKey;
import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.ColorSetting;
import dev.rixsclient.render.Renderer2D;

/** W A S D, espaço e botões do mouse com CPS. Só mostra o que você aperta. */
public final class KeystrokesModule extends Module {
    private static final float K = 22;
    private static final float GAP = 2;
    private final BooleanSetting showMouse = setting(new BooleanSetting("showMouse", true));
    private final BooleanSetting showSpace = setting(new BooleanSetting("showSpace", true));
    private final ColorSetting idle = setting(new ColorSetting("idleColor", 0x80000000));
    private final ColorSetting pressed = setting(new ColorSetting("pressedColor", 0xC0FFFFFF));
    private final ColorSetting textColor = setting(new ColorSetting("textColor", 0xFFFFFFFF));
    private final CpsModule cps;

    public KeystrokesModule(ModuleContext ctx, CpsModule cps) {
        super("keystrokes", Category.HUD, "keyboard", true, false);
        this.cps = cps;
        hud(
                new BaseHud("keystrokes", new HudPosition(Anchor.BOTTOM_RIGHT, -4, -4, 1)) {
                    @Override
                    public double width(Renderer2D r) {
                        return K * 3 + GAP * 2;
                    }

                    @Override
                    public double height(Renderer2D r) {
                        float h = K * 2 + GAP;
                        if (showMouse.on()) {
                            h += K + GAP;
                        }
                        if (showSpace.on()) {
                            h += 10 + GAP;
                        }
                        return h;
                    }

                    @Override
                    public void render(Renderer2D r, boolean editing) {
                        draw(r);
                    }
                });
    }

    private void key(
            Renderer2D r,
            float x,
            float y,
            float w,
            float h,
            String label,
            boolean down,
            String sub) {
        r.fillRoundedRect(x, y, w, h, 3, down ? pressed.get() : idle.get());
        int tc = down ? 0xFF000000 : textColor.argb(System.currentTimeMillis(), x);
        float ty = sub == null ? y + (h - r.fontHeight()) / 2 + 1 : y + 3;
        r.drawCenteredText(label, x + w / 2, ty, tc, !down);
        if (sub != null) {
            r.push();
            r.translate(x + w / 2, y + h - 8);
            r.scale(0.5f);
            r.drawCenteredText(sub, 0, 0, tc, false);
            r.pop();
        }
    }

    private boolean down(MovementKey k) {
        return game != null && game.inWorld() && !game.inGui() && game.isMovementKeyDown(k);
    }

    private String name(MovementKey k, String fallback) {
        return game == null ? fallback : game.keyName(k);
    }

    void draw(Renderer2D r) {
        key(r, K + GAP, 0, K, K, name(MovementKey.FORWARD, "W"), down(MovementKey.FORWARD), null);
        float y = K + GAP;
        key(r, 0, y, K, K, name(MovementKey.LEFT, "A"), down(MovementKey.LEFT), null);
        key(r, K + GAP, y, K, K, name(MovementKey.BACK, "S"), down(MovementKey.BACK), null);
        key(r, (K + GAP) * 2, y, K, K, name(MovementKey.RIGHT, "D"), down(MovementKey.RIGHT), null);
        y += K + GAP;
        if (showMouse.on()) {
            float mw = (K * 3 + GAP) / 2;
            boolean inGame = game != null && game.inWorld() && !game.inGui();
            key(r, 0, y, mw, K, "LMB", inGame && game.isMouseDown(0), cps.left().cps() + " CPS");
            key(
                    r,
                    mw + GAP,
                    y,
                    mw,
                    K,
                    "RMB",
                    inGame && game.isMouseDown(1),
                    cps.right().cps() + " CPS");
            y += K + GAP;
        }
        if (showSpace.on()) {
            boolean d = down(MovementKey.JUMP);
            r.fillRoundedRect(0, y, K * 3 + GAP * 2, 10, 3, d ? pressed.get() : idle.get());
            r.fillRect(K, y + 4, K + GAP * 2, 2, d ? 0xFF000000 : textColor.get());
        }
    }
}
