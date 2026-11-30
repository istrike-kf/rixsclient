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

    /** Gira o ponto (x, y, z) como o ModelPart gira: X por dentro, depois Z. */
    private static float[] rotXZ(float x, float y, float z, float pitch, float roll) {
        float cp = (float) Math.cos(pitch);
        float sp = (float) Math.sin(pitch);
        float y1 = y * cp - z * sp;
        float z1 = y * sp + z * cp;
        float cr = (float) Math.cos(roll);
        float sr = (float) Math.sin(roll);
        return new float[] {x * cr - y1 * sr, x * sr + y1 * cr, z1};
    }

    /**
     * Reboladinha (agachadinho rebolando): pernas abertas e dobradas com os pés plantados, quadril
     * empinado indo de um lado pro outro no ritmo e quicando no tempo forte, braços soltos
     * balançando atrasados e a cabeça no embalo.
     */
    static float[][] reboladinha(float t) {
        float[] a = new float[18];
        float[] o = new float[18];
        float period = 0.8f; // um vai-e-vem do quadril
        float ph = t / period * 2 * PI;
        float in = smooth(t / 0.45f);
        float sway = (float) Math.sin(ph);
        float bounce = (float) Math.abs(Math.sin(ph));
        // Corpo: inclinado pra frente (quadril empinado), rebolando de lado e girando um pouco.
        float pitch = 0.38f * in;
        float roll = 0.26f * sway * in;
        float yaw = 0.18f * (float) Math.sin(ph + 0.4f) * in;
        float dip = (5.2f + 1.3f * bounce) * in;
        a[3] = pitch;
        a[4] = yaw;
        a[5] = roll;
        o[4] = dip;
        // Cabeça: fica reta (compensa o corpo) e balança no tempo.
        a[0] = -pitch * 0.7f + 0.12f * (float) Math.sin(2 * ph + 0.9f) * in;
        a[1] = -0.5f * yaw;
        a[2] = -0.7f * roll;
        o[1] = dip;
        // Ombros e quadril acompanham o giro do corpo (em volta do pescoço).
        float[] shoulderX = {-5, 5};
        float[] hipX = {-1.9f, 1.9f};
        float[] footX = {-4.2f, 4.2f};
        for (int side = 0; side < 2; side++) {
            float sign = side == 0 ? 1 : -1;
            float[] sh = rotXZ(shoulderX[side], 2, 0, pitch, roll);
            o[6 + side * 3] = sh[0] - shoulderX[side];
            o[7 + side * 3] = sh[1] - 2 + dip;
            o[8 + side * 3] = sh[2];
            // Braços soltos: abertos e balançando atrasados em relação ao quadril.
            float swing = 0.42f * (float) Math.sin(ph - 0.9f) * sign;
            a[6 + side * 3] = (pitch * 0.6f + swing) * in;
            a[8 + side * 3] = sign * (0.32f + 0.14f * bounce) * in;
            a[7 + side * 3] = 0;
            // Pernas: o quadril vai com o corpo; a perna se inclina e dobra para o pé ficar parado.
            float[] hip = rotXZ(hipX[side], 12, 0, pitch, roll);
            float px = hip[0];
            float py = hip[1] + dip;
            o[12 + side * 3] = (px - hipX[side]) * in;
            o[13 + side * 3] = py - 12;
            o[14 + side * 3] = hip[2];
            float fx = hipX[side] + (footX[side] - hipX[side]) * in;
            float dx = px - fx;
            float dy = 24 - py;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            float legRoll = (float) Math.atan2(dx, dy);
            float legPitch = -(float) Math.acos(Math.min(1, len / 12f));
            a[12 + side * 3] = legPitch;
            a[14 + side * 3] = legRoll;
        }
        return new float[][] {a, o};
    }
}
