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

    private static net.minecraft.util.Identifier skin;
    private static boolean skinTried;

    private static boolean isLocal(Object player) {
        return player != null && player == MinecraftClient.getInstance().player;
    }

    /** Capa do Rixs Client para o jogador local (os outros não veem: é só na sua tela). */
    public static net.minecraft.util.Identifier cape(Object player) {
        RixsCore core = RixsClientMod.core();
        if (core == null || !isLocal(player)) {
            return null;
        }
        String id = core.cosmetics().cape();
        return id == null ? null : Textures.get("cape/" + id);
    }

    /** Skin local escolhida no launcher (conta offline), carregada uma vez. */
    public static net.minecraft.util.Identifier skin(Object player) {
        RixsCore core = RixsClientMod.core();
        if (core == null || !isLocal(player) || core.launcher().skinPath == null) {
            return null;
        }
        if (!skinTried) {
            skinTried = true;
            try {
                java.awt.image.BufferedImage img =
                        javax.imageio.ImageIO.read(new java.io.File(core.launcher().skinPath));
                if (img != null
                        && img.getWidth() == 64
                        && (img.getHeight() == 64 || img.getHeight() == 32)) {
                    skin =
                            MinecraftClient.getInstance()
                                    .getTextureManager()
                                    .registerDynamicTexture(
                                            "rixsclient_skin",
                                            new net.minecraft.client.texture
                                                    .NativeImageBackedTexture(toModern(img)));
                }
            } catch (Exception e) {
                core.game().log("WARN", "Skin local não carregou: " + e);
            }
        }
        return skin;
    }

    /** Skin antiga (64×32) vira o formato da 1.8 (64×64), copiando braço e perna. */
    static java.awt.image.BufferedImage toModern(java.awt.image.BufferedImage img) {
        if (img.getHeight() == 64) {
            return img;
        }
        java.awt.image.BufferedImage out =
                new java.awt.image.BufferedImage(
                        64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.drawImage(img, 0, 0, null);
        g.drawImage(img.getSubimage(0, 16, 16, 16), 16, 48, null);
        g.drawImage(img.getSubimage(40, 16, 16, 16), 32, 48, null);
        g.dispose();
        return out;
    }

    /** "slim" ou "default" para o jogador local com skin local. */
    public static String skinModel(Object player) {
        RixsCore core = RixsClientMod.core();
        if (skin(player) == null) {
            return null;
        }
        return "slim".equals(core.launcher().skinModel) ? "slim" : "default";
    }

    public static float fov(float fov) {
        return post(new Events.Fov(fov)).fov;
    }
}
