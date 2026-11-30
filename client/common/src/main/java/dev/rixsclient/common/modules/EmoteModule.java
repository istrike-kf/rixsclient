package dev.rixsclient.common.modules;

import dev.rixsclient.common.event.Events;
import dev.rixsclient.common.game.MovementKey;
import dev.rixsclient.common.module.Category;
import dev.rixsclient.common.module.Module;
import dev.rixsclient.common.setting.BooleanSetting;
import dev.rixsclient.common.setting.KeybindSetting;
import java.util.function.Consumer;

/**
 * Emotes: roda de emotes numa tecla, poses animadas do seu personagem (só você vê) e a câmera
 * virando para te mostrar de frente. Andar para o emote.
 */
public final class EmoteModule extends Module {
    /** Emotes da roda, na ordem. */
    public static final String[] EMOTES = {
        "acenar", "dancar", "dab", "aplaudir", "comemorar", "t_pose", "floss", "facepalm"
    };

    private final KeybindSetting wheelKey = setting(new KeybindSetting("wheelKey", 34)); // G
    private final BooleanSetting camera = setting(new BooleanSetting("camera", true));
    private final Runnable openWheel;
    private final ModuleContext ctx;
    private String current;
    private long start;
    private int savedPerspective = -1;

    /** Duração de cada emote (ms). */
    public static final long DURATION = 6000;

    public EmoteModule(ModuleContext ctx, Runnable openWheel) {
        super("emotes", Category.VISUAL, "emote", true, false);
        this.ctx = ctx;
        this.openWheel = openWheel;
    }

    /** Emote tocando agora, ou nulo. */
    public String current() {
        return current;
    }

    /** Segundos desde o começo do emote. */
    public float time() {
        return (ctx.clock.getAsLong() - start) / 1000f;
    }

    public void play(String emote) {
        if (game == null || !game.inWorld()) {
            return;
        }
        current = emote;
        start = ctx.clock.getAsLong();
        if (camera.on() && savedPerspective < 0) {
            savedPerspective = game.perspective();
            game.setPerspective(2);
        }
    }

    public void stop() {
        current = null;
        if (savedPerspective >= 0 && game != null) {
            game.setPerspective(savedPerspective);
        }
        savedPerspective = -1;
    }

    @Override
    protected void onSubscribe() {
        on(
                Events.KeyInput.class,
                e -> {
                    if (e.pressed && !e.inGui && wheelKey.isBound() && e.key == wheelKey.get()) {
                        openWheel.run();
                    }
                });
        on(
                Events.ClientTick.class,
                e -> {
                    if (!e.pre || current == null || game == null) {
                        return;
                    }
                    boolean moving = false;
                    for (MovementKey k : MovementKey.values()) {
                        if (k != MovementKey.SNEAK && game.isMovementKeyDown(k)) {
                            moving = true;
                        }
                    }
                    if (!game.inWorld()
                            || ctx.clock.getAsLong() - start > DURATION
                            || (moving && time() > 0.3f)) {
                        stop();
                    }
                });
    }

    @Override
    protected void onDisable() {
        stop();
    }

    // ---------------------------------------------------------------- poses

    private static final float PI = (float) Math.PI;

    /**
     * Ângulos do modelo (radianos) para o emote no tempo {@code t}: 18 valores, (x, y, z) de
     * cabeça, corpo, braço direito, braço esquerdo, perna direita e perna esquerda. Nulo para não
     * mexer.
     */
    public static float[] pose(String emote, float t, Consumer<String> unknown) {
        float[] a = new float[18];
        float s = (float) Math.sin(t * 6);
        float f = (float) Math.sin(t * 10);
        switch (emote == null ? "" : emote) {
            case "acenar":
                a[6] = -PI * 0.95f;
                a[8] = 0.25f + 0.35f * f;
                break;
            case "dancar":
                a[6] = -PI / 2 + 1.1f * s;
                a[9] = -PI / 2 - 1.1f * s;
                a[12] = 0.5f * s;
                a[15] = -0.5f * s;
                a[4] = 0.25f * s;
                a[1] = 0.3f * s;
                break;
            case "dab":
                a[0] = 0.6f;
                a[1] = -0.5f;
                a[6] = -PI * 0.75f;
                a[8] = 0.5f;
                a[9] = -PI / 2 + 0.2f;
                a[10] = 1.0f;
                break;
            case "aplaudir":
                a[6] = -PI / 2;
                a[9] = -PI / 2;
                a[7] = -0.25f - 0.3f * Math.abs(f);
                a[10] = 0.25f + 0.3f * Math.abs(f);
                break;
            case "comemorar":
                a[6] = -PI + 0.2f * s;
                a[9] = -PI - 0.2f * s;
                a[8] = 0.25f;
                a[11] = -0.25f;
                a[0] = -0.3f;
                break;
            case "t_pose":
                a[8] = PI / 2;
                a[11] = -PI / 2;
                break;
            case "floss":
                a[8] = 0.45f + 0.45f * s;
                a[11] = -0.45f + 0.45f * s;
                a[6] = 0.35f * (float) Math.sin(t * 12);
                a[9] = -0.35f * (float) Math.sin(t * 12);
                a[4] = 0.2f * s;
                break;
            case "facepalm":
                a[0] = 0.45f;
                a[6] = -PI * 0.62f;
                a[7] = -0.55f;
                break;
            default:
                if (unknown != null) {
                    unknown.accept(emote);
                }
                return null;
        }
        return a;
    }
}
