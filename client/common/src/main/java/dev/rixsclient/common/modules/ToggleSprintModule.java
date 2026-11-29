package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.game.MovementKey;
import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.hud.TextHudElement;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import java.util.Collections;

/**
 * Toggle Sprint: aperte a tecla de correr uma vez para deixar ligado. Só segura a tecla por você (o
 * mesmo que o jogador faria apertando), sem mexer em pacotes nem velocidade.
 */
public final class ToggleSprintModule extends Module {
    private final BooleanSetting showHud = setting(new BooleanSetting("showHud", true));
    private boolean toggled;
    private boolean wasDown;

    public ToggleSprintModule(ModuleContext ctx) {
        super("togglesprint", Category.MOVEMENT, "run", false, false);
        hud(
                new TextHudElement(
                        "togglesprint",
                        new HudPosition(Anchor.BOTTOM_LEFT, 4, -4, 1),
                        ctx.style,
                        () ->
                                toggled && showHud.on()
                                        ? Collections.singletonList(
                                                ctx.t("module.togglesprint.active"))
                                        : Collections.emptyList(),
                        () -> Collections.singletonList(ctx.t("module.togglesprint.active")),
                        () -> toggled && showHud.on()));
    }

    public boolean toggled() {
        return toggled;
    }

    @Override
    protected void onSubscribe() {
        on(
                Events.ClientTick.class,
                e -> {
                    if (!e.pre || !game.inWorld()) {
                        return;
                    }
                    boolean down = game.isSprintKeyPhysicallyDown();
                    if (down && !wasDown && !game.inGui()) {
                        toggled = !toggled;
                    }
                    wasDown = down;
                    // Andar para trás ou agachar desliga o "segurar" (como o jogo faria).
                    boolean blocked = game.isMovementKeyDown(MovementKey.SNEAK);
                    if (toggled && !blocked) {
                        game.setSprintKey(true);
                    } else if (!down) {
                        game.setSprintKey(false);
                    }
                });
    }

    @Override
    protected void onDisable() {
        toggled = false;
        if (game != null) {
            game.setSprintKey(false);
        }
    }
}
