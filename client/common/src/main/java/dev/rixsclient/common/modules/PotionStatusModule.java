package dev.rixsclient.common.modules;

import dev.rixsclient.common.game.EffectInfo;
import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.render.Renderer2D;
import java.util.Collections;
import java.util.List;

/** Efeitos ativos com ícone, nível e tempo; pisca nos últimos 10 segundos. */
public final class PotionStatusModule extends Module {
    private final BooleanSetting blink = setting(new BooleanSetting("blink", true));
    private final BooleanSetting showIcon = setting(new BooleanSetting("showIcon", true));
    private static final String[] ROMAN = {
        "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"
    };

    public PotionStatusModule(ModuleContext ctx) {
        super("potionstatus", Category.HUD, "potion", true, false);
        hud(
                new BaseHud("potionstatus", new HudPosition(Anchor.MIDDLE_LEFT, 4, 0, 1)) {
                    private List<EffectInfo> current(boolean editing) {
                        List<EffectInfo> e =
                                game == null ? Collections.<EffectInfo>emptyList() : game.effects();
                        if (e.isEmpty() && editing) {
                            return Collections.singletonList(
                                    new EffectInfo(ctx.t("hud.examplePotion"), 1, 20 * 95, 0));
                        }
                        return e;
                    }

                    @Override
                    public double width(Renderer2D r) {
                        float max = 0;
                        for (EffectInfo e : current(true)) {
                            max =
                                    Math.max(
                                            max,
                                            Math.max(
                                                    r.textWidth(e.name + " " + roman(e.amplifier)),
                                                    r.textWidth(e.formattedTime())));
                        }
                        return max + (showIcon.on() ? 22 : 0);
                    }

                    @Override
                    public double height(Renderer2D r) {
                        return Math.max(1, current(true).size()) * 22 - 4;
                    }

                    @Override
                    public boolean visible() {
                        return game != null && game.inWorld() && !game.effects().isEmpty();
                    }

                    @Override
                    public void render(Renderer2D r, boolean editing) {
                        float y = 0;
                        long now = System.currentTimeMillis();
                        for (EffectInfo e : current(editing)) {
                            boolean hidden =
                                    blink.on() && e.durationTicks < 200 && (now / 400) % 2 == 0;
                            float tx = 0;
                            if (showIcon.on()) {
                                if (e.iconIndex >= 0) {
                                    r.drawEffectIcon(e.iconIndex, 0, y);
                                }
                                tx = 22;
                            }
                            if (!hidden) {
                                r.drawText(
                                        e.name + " " + roman(e.amplifier),
                                        tx,
                                        y + 1,
                                        0xFFFFFFFF,
                                        true);
                                r.drawText(e.formattedTime(), tx, y + 10, 0xFFAAAAAA, true);
                            }
                            y += 22;
                        }
                    }
                });
    }

    public static String roman(int amplifier) {
        return amplifier >= 0 && amplifier < ROMAN.length
                ? ROMAN[amplifier]
                : String.valueOf(amplifier + 1);
    }
}
