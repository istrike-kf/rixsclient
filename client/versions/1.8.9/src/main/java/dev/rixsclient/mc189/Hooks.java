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
        if (id == null) {
            return null;
        }
        int frames = dev.rixsclient.common.modules.CosmeticsModule.capeFrames(id);
        if (frames > 1) {
            int f = (int) ((System.currentTimeMillis() / 120) % frames);
            return Textures.frame("cape/" + id, f, frames);
        }
        return Textures.get("cape/" + id);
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

    /** Módulo ligado (por id e tipo), ou nulo. */
    static <M extends dev.rixsclient.common.module.Module> M module(String id, Class<M> type) {
        RixsCore core = RixsClientMod.core();
        if (core == null) {
            return null;
        }
        dev.rixsclient.common.module.Module m = core.modules().get(id);
        return m != null && m.isEnabled() && type.isInstance(m) ? type.cast(m) : null;
    }

    /** Mensagem chegando no chat. Devolve o texto a mostrar no lugar (ou nulo = como veio). */
    public static boolean chatReceived(
            net.minecraft.client.gui.hud.ChatHud hud, net.minecraft.text.Text text) {
        post(new Events.ChatReceive(text.asUnformattedString()));
        dev.rixsclient.common.modules.WorldModules.Chat chat =
                module("chat", dev.rixsclient.common.modules.WorldModules.Chat.class);
        if (chat == null) {
            return false;
        }
        dev.rixsclient.common.modules.WorldModules.Chat.Line line =
                chat.onMessage(text.asUnformattedString());
        net.minecraft.text.Text out = new net.minecraft.text.LiteralText("");
        if (!line.prefix.isEmpty()) {
            out.append(gray(line.prefix));
        }
        out.append(text);
        if (line.count > 1) {
            out.append(gray(line.suffix()));
        }
        hud.addMessage(out, line.id);
        return true;
    }

    private static net.minecraft.text.Text gray(String s) {
        net.minecraft.text.Text t = new net.minecraft.text.LiteralText(s);
        t.setStyle(
                new net.minecraft.text.Style().setFormatting(net.minecraft.util.Formatting.GRAY));
        return t;
    }

    public static boolean scoreboardHidden() {
        dev.rixsclient.common.modules.WorldModules.Scoreboard s =
                module("scoreboard", dev.rixsclient.common.modules.WorldModules.Scoreboard.class);
        return s != null && s.hidden();
    }

    public static boolean scoreboardHideNumbers() {
        dev.rixsclient.common.modules.WorldModules.Scoreboard s =
                module("scoreboard", dev.rixsclient.common.modules.WorldModules.Scoreboard.class);
        return s != null && s.hideNumbers();
    }

    /** Cor do contorno do bloco (ou nulo = padrão). */
    public static float[] outlineColor() {
        dev.rixsclient.common.modules.WorldModules.BlockOutline o =
                module(
                        "blockoutline",
                        dev.rixsclient.common.modules.WorldModules.BlockOutline.class);
        if (o == null) {
            return null;
        }
        int c = o.argb(System.currentTimeMillis());
        return new float[] {
            ((c >> 16) & 0xFF) / 255f,
            ((c >> 8) & 0xFF) / 255f,
            (c & 0xFF) / 255f,
            ((c >>> 24) & 0xFF) / 255f
        };
    }

    public static float outlineWidth(float vanilla) {
        dev.rixsclient.common.modules.WorldModules.BlockOutline o =
                module(
                        "blockoutline",
                        dev.rixsclient.common.modules.WorldModules.BlockOutline.class);
        return o == null ? vanilla : o.width();
    }

    /** Hora fixa do Time Changer, ou -1. */
    public static long fixedTime() {
        dev.rixsclient.common.modules.WorldModules.TimeChanger t =
                module("timechanger", dev.rixsclient.common.modules.WorldModules.TimeChanger.class);
        return t == null ? -1 : t.time();
    }

    public static boolean clearWeather() {
        dev.rixsclient.common.modules.WorldModules.TimeChanger t =
                module("timechanger", dev.rixsclient.common.modules.WorldModules.TimeChanger.class);
        return t != null && t.clearWeather();
    }

    public static float lowFire() {
        dev.rixsclient.common.modules.WorldModules.LowFire f =
                module("lowfire", dev.rixsclient.common.modules.WorldModules.LowFire.class);
        return f == null ? 0f : f.offset();
    }

    /** Mostrar a própria nametag (F5)? */
    public static boolean ownNametag(Object entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return entity == mc.player
                && mc.options.perspective != 0
                && module("ownnametag", dev.rixsclient.common.module.Module.class) != null
                && mc.currentScreen == null;
    }

    public static boolean textureAnimations() {
        dev.rixsclient.common.modules.PerformanceModule p =
                module("performance", dev.rixsclient.common.modules.PerformanceModule.class);
        return p == null || p.textureAnimations();
    }

    public static boolean entityCulling() {
        dev.rixsclient.common.modules.PerformanceModule p =
                module("performance", dev.rixsclient.common.modules.PerformanceModule.class);
        return p != null && p.entityCulling();
    }

    /** Cor das bordas de chunk, ou 0 se desligado. */
    public static int chunkBorders() {
        dev.rixsclient.common.modules.WorldModules.ChunkBorders c =
                module(
                        "chunkborders",
                        dev.rixsclient.common.modules.WorldModules.ChunkBorders.class);
        return c == null ? 0 : c.argb(System.currentTimeMillis());
    }

    public static String hat(Object player) {
        RixsCore core = RixsClientMod.core();
        return core == null || !isLocal(player) ? null : core.cosmetics().hat();
    }

    public static String wings(Object player) {
        RixsCore core = RixsClientMod.core();
        return core == null || !isLocal(player) ? null : core.cosmetics().wings();
    }
}
