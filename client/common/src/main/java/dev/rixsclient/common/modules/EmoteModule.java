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
        "acenar",
        "dancar",
        "reboladinha",
        "dab",
        "aplaudir",
        "comemorar",
        "t_pose",
        "floss",
        "facepalm"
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
            case "reboladinha":
                return reboladinha(t)[0];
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

    /**
     * Deslocamento dos pontos de giro (x, y, z de cabeça, corpo, braços e pernas, em pixels do
     * modelo) para emotes que mexem o quadril. Nulo para não mexer.
     */
    public static float[] offsets(String emote, float t) {
        if ("reboladinha".equals(emote)) {
            return reboladinha(t)[1];
        }
        return null;
    }

    private static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    /**
     * Reboladinha: o quadril desenha um "8" no ritmo (o corpo gira pelo pescoço, então a cintura
     * vai de um lado pro outro), os pés ficam plantados no chão, o corpo desce no tempo forte, a
     * cabeça compensa com malemolência e os braços se revezam: um sobe solto, o outro fica na
     * cintura.
     */
    static float[][] reboladinha(float t) {
        float[] a = new float[18];
        float[] o = new float[18];
        float period = 1.2f; // um vai-e-vem do quadril (~100 BPM)
        float ph = t / period * 2 * PI;
        // Entra devagar no primeiro meio segundo.
        float in = smooth(t / 0.5f);
        float roll = 0.2f * (float) Math.sin(ph) * in;
        float twist = 0.32f * (float) Math.sin(2 * ph + 0.6f) * in;
        float dip = 0.9f * (0.5f - 0.5f * (float) Math.cos(2 * ph)) * in;
        float lean = -0.06f * in;
        // Corpo (gira em volta do pescoço).
        a[3] = lean;
        a[4] = twist;
        a[5] = roll;
        o[4] = dip;
        // Cabeça: compensa o corpo e balança no tempo.
        a[0] = 0.1f * (float) Math.sin(2 * ph + 1.2f) * in;
        a[1] = -0.45f * twist;
        a[2] = -0.75f * roll + 0.06f * (float) Math.sin(ph + 1.5f) * in;
        o[1] = dip;
        // Ombros acompanham o giro do corpo.
        float cr = (float) Math.cos(roll);
        float sr = (float) Math.sin(roll);
        float[] shoulderX = {-5, 5};
        float[] hipX = {-1.9f, 1.9f};
        for (int side = 0; side < 2; side++) {
            float sx = shoulderX[side];
            float sy = 2;
            o[6 + side * 3] = sx * cr - sy * sr - sx;
            o[7 + side * 3] = sx * sr + sy * cr - sy + dip;
            // Quadril: a cintura sai para o lado; a perna inclina para o pé ficar onde estava.
            float hx = hipX[side];
            float hy = 12;
            float dx = hx * cr - hy * sr - hx;
            float dy = hx * sr + hy * cr - hy;
            o[12 + side * 3] = dx;
            o[13 + side * 3] = dy + dip * 0.35f;
            a[14 + side * 3] = (float) Math.asin(Math.max(-1, Math.min(1, dx / 12f)));
        }
        // Joelhos: a perna do lado para onde o quadril vai dobra um pouco para frente.
        a[12] = -0.22f * Math.max(0, (float) Math.sin(ph)) * in;
        a[15] = -0.22f * Math.max(0, -(float) Math.sin(ph)) * in;
        // Braços se revezam a cada 4 tempos: um no alto, solto; o outro na cintura.
        float cycle = (t % (period * 4)) / (period * 4);
        float right = smooth((float) Math.sin(cycle * 2 * PI) * 2 + 0.5f);
        float lag = (float) Math.sin(ph - 0.7f);
        float up = -2.55f + 0.22f * lag;
        float upRoll = 0.25f * (float) Math.sin(ph * 0.5f);
        float hipArm = 0.2f + 0.1f * lag;
        float hipRoll = 0.45f;
        a[6] = (right * up + (1 - right) * hipArm) * in;
        a[8] = (right * -upRoll + (1 - right) * hipRoll) * in;
        a[7] = 0.15f * lag * in;
        a[9] = ((1 - right) * up + right * hipArm) * in;
        a[11] = ((1 - right) * upRoll + right * -hipRoll) * in;
        a[10] = -0.15f * lag * in;
        return new float[][] {a, o};
    }
}
