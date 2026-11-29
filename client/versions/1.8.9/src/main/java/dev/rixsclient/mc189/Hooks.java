package dev.rixsclient.mc189;

import dev.rixsclient.common.core.RixsCore;
import dev.rixsclient.common.event.Event;
import dev.rixsclient.common.event.Events;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;

/** Pontes chamadas pelos Mixins (mantém os Mixins curtos). */
public final class Hooks {
    private Hooks() {}

    private static <E extends Event> E post(E event) {
        RixsCore core = RixsClientMod.core();
        return core == null ? event : core.modules().bus().post(event);
    }

    public static void tick(boolean pre) {
        post(new Events.ClientTick(pre));
    }

    public static void renderHud(float partialTicks) {
        Window w = new Window(MinecraftClient.getInstance());
        post(
                new Events.RenderHud(
                        McRenderer.INSTANCE,
                        (int) w.getScaledWidth(),
                        (int) w.getScaledHeight(),
                        partialTicks));
    }

    /** Devolve false se um módulo desenhou a própria mira. */
    public static boolean crosshair() {
        Window w = new Window(MinecraftClient.getInstance());
        return !post(new Events.RenderCrosshair(
                        McRenderer.INSTANCE, (int) w.getScaledWidth(), (int) w.getScaledHeight()))
                .isCancelled();
    }

    /** Teclas e botões do mouse durante o jogo (códigos negativos = mouse, -100 + botão). */
    public static void key(int code, boolean pressed) {
        boolean inGui = MinecraftClient.getInstance().currentScreen != null;
        if (code < 0) {
            post(new Events.MouseInput(code + 100, pressed, inGui));
        } else if (code > 0) {
            post(new Events.KeyInput(code, pressed, inGui));
        }
    }

    /** Devolve true se um módulo usou a rodinha (o item da hotbar não muda). */
    public static boolean scroll(int amount) {
        return post(new Events.MouseScroll(amount)).isCancelled();
    }

    /** O jogador acertou alguém: só mede a distância (olhos até o alvo). */
    public static void attack(
            net.minecraft.entity.player.PlayerEntity player, net.minecraft.entity.Entity target) {
        double eyeY = player.y + player.getEyeHeight();
        double dx = target.x - player.x;
        double dz = target.z - player.z;
        double dy = (target.y + target.getEyeHeight() / 2) - eyeY;
        // Distância até o centro do alvo, menos metade da largura da hitbox (aprox. 0.3).
        double d = Math.max(0, Math.sqrt(dx * dx + dy * dy + dz * dz) - 0.3);
        post(new Events.AttackEntity(d));
    }

    /** Devolve true se a partícula deve ser descartada (limite de desempenho). */
    public static boolean dropParticle() {
        return post(new Events.SpawnParticle()).isCancelled();
    }

    /**
     * Devolve true se a mensagem foi tratada pelo client (ex.: /rixsbench) e não deve ir ao
     * servidor.
     */
    public static boolean chat(String message) {
        return post(new Events.ChatSend(message)).isCancelled();
    }

    public static float fov(float fov) {
        return post(new Events.Fov(fov)).fov;
    }
}
