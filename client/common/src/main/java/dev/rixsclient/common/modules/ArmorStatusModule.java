package dev.rixsclient.common.modules;

import dev.rixsclient.common.game.ItemInfo;
import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.ModeSetting;
import dev.rixsclient.render.Renderer2D;
import java.util.List;

/** Durabilidade da armadura e do item na mão. */
public final class ArmorStatusModule extends Module {
    private final ModeSetting display =
            setting(new ModeSetting("display", "number", "number", "percent", "none"));
    private final BooleanSetting showHeld = setting(new BooleanSetting("showHeld", true));
    private final ModuleContext ctx;

    public ArmorStatusModule(ModuleContext ctx) {
        super("armorstatus", Category.HUD, "shield", true, false);
        this.ctx = ctx;
        hud(
                new BaseHud("armorstatus", new HudPosition(Anchor.MIDDLE_RIGHT, -4, -24, 1)) {
                    @Override
                    public double width(Renderer2D r) {
                        return 16
                                + 4
                                + Math.max(r.textWidth("1561"), r.textWidth(ctx.t("hud.example")))
                                + 2;
                    }

                    @Override
                    public double height(Renderer2D r) {
                        return (showHeld.on() ? 5 : 4) * 18 - 2;
                    }

                    @Override
                    public boolean visible() {
                        return game != null && game.inWorld();
                    }

                    @Override
                    public void render(Renderer2D r, boolean editing) {
                        draw(r, editing);
                    }
                });
    }

    /** Texto da durabilidade conforme a opção escolhida. */
    public static String label(ItemInfo item, String mode) {
        if (item == null) {
            return "";
        }
        double d = item.durability();
        if (d < 0) {
            return item.count > 1 ? String.valueOf(item.count) : "";
        }
        switch (mode) {
            case "percent":
                return Math.round(d * 100) + "%";
            case "none":
                return "";
            default:
                return String.valueOf(item.maxDamage - item.damage);
        }
    }

    /** Cor pela durabilidade: verde, amarelo, vermelho. */
    public static int color(double durability) {
        if (durability < 0) {
            return 0xFFFFFFFF;
        }
        return durability > 0.5 ? 0xFF55FF55 : durability > 0.2 ? 0xFFFFFF55 : 0xFFFF5555;
    }

    private void draw(Renderer2D r, boolean editing) {
        List<ItemInfo> items = game == null ? null : game.armorAndHeld();
        int rows = showHeld.on() ? 5 : 4;
        for (int i = 0; i < rows; i++) {
            ItemInfo item = items != null && i < items.size() ? items.get(i) : null;
            float y = i * 18;
            if (item == null) {
                if (editing) {
                    r.fillRoundedRect(0, y, 16, 16, 2, 0x40FFFFFF);
                    r.drawText(ctx.t("hud.example"), 20, y + 4, 0xFFAAAAAA, true);
                }
                continue;
            }
            r.drawItem(item.handle, 0, y);
            String text = label(item, display.get());
            if (!text.isEmpty()) {
                r.drawText(text, 20, y + 4, color(item.durability()), true);
            }
        }
    }
}
