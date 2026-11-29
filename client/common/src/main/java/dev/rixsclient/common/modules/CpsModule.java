package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.hud.Anchor;
import dev.rixsclient.common.hud.HudPosition;
import dev.rixsclient.common.hud.TextHudElement;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.ModeSetting;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;

/** Cliques por segundo (só conta, nunca clica sozinho). */
public final class CpsModule extends Module {
    private final ModeSetting mode = setting(new ModeSetting("mode", "both", "left", "both"));
    private final ClickCounter left;
    private final ClickCounter right;

    /** Conta cliques no último segundo. */
    public static final class ClickCounter {
        private final Deque<Long> clicks = new ArrayDeque<>();
        private final java.util.function.LongSupplier clock;

        public ClickCounter(java.util.function.LongSupplier clock) {
            this.clock = clock;
        }

        public void click() {
            clicks.addLast(clock.getAsLong());
        }

        public int cps() {
            long now = clock.getAsLong();
            while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) {
                clicks.removeFirst();
            }
            return clicks.size();
        }
    }

    public CpsModule(ModuleContext ctx) {
        super("cps", Category.HUD, "mouse", true, false);
        left = new ClickCounter(ctx.clock);
        right = new ClickCounter(ctx.clock);
        hud(
                new TextHudElement(
                        "cps",
                        new HudPosition(Anchor.TOP_LEFT, 4, 22, 1),
                        ctx.style,
                        () -> Collections.singletonList(text(left.cps(), right.cps())),
                        () -> Collections.singletonList(text(12, 6)),
                        () -> true));
    }

    public ClickCounter left() {
        return left;
    }

    public ClickCounter right() {
        return right;
    }

    private String text(int l, int r) {
        return mode.is("left") ? l + " CPS" : l + " | " + r + " CPS";
    }

    @Override
    protected void onSubscribe() {
        on(
                Events.MouseInput.class,
                e -> {
                    if (!e.pressed || e.inGui) {
                        return;
                    }
                    if (e.button == 0) {
                        left.click();
                    } else if (e.button == 1) {
                        right.click();
                    }
                });
    }
}
