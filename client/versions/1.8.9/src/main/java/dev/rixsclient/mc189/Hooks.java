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
        if (pre && RixsClientMod.core() != null) {
            syncHitboxes();
            syncShader();
        }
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
        dev.rixsclient.common.modules.QolModules.FovChanger f = fovChanger();
        if (f != null) {
            float base = MinecraftClient.getInstance().options.fov;
            if (base > 1) {
                fov = fov * f.fov() / base;
            }
        }
        return post(new Events.Fov(fov)).fov;
    }

    public static dev.rixsclient.common.modules.QolModules.FovChanger fovChanger() {
        return module("fovchanger", dev.rixsclient.common.modules.QolModules.FovChanger.class);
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
        if (dev.rixsclient.common.modules.QolModules.Streamer.on()
                && MinecraftClient.getInstance().player != null) {
            String nick = MinecraftClient.getInstance().getSession().getUsername();
            String formatted = text.asFormattedString();
            String hidden =
                    dev.rixsclient.common.modules.QolModules.Streamer.hideName(formatted, nick);
            if (!hidden.equals(formatted)) {
                text = new net.minecraft.text.LiteralText(hidden);
                dev.rixsclient.common.modules.WorldModules.Chat c =
                        module("chat", dev.rixsclient.common.modules.WorldModules.Chat.class);
                if (c == null) {
                    hud.addMessage(text, 0);
                    return true;
                }
            }
        }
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

    // ------------------------------------------------------------ visual do Rixs nas telas

    private static dev.rixsclient.common.modules.ThemeModule theme() {
        RixsCore core = RixsClientMod.core();
        return core == null ? null : core.theme();
    }

    /** Fundo das telas do Rixs ligado? (antes do client iniciar, também usa o fundo do Rixs) */
    public static boolean styledBackgroundOn() {
        dev.rixsclient.common.modules.ThemeModule t = theme();
        return t == null || t.backgrounds();
    }

    public static boolean styledButtons() {
        dev.rixsclient.common.modules.ThemeModule t = theme();
        return t == null || t.buttons();
    }

    /** Desenha o fundo do Rixs. Devolve false para deixar o fundo do Minecraft. */
    public static boolean styledBackground(boolean inWorld, int width, int height) {
        if (!styledBackgroundOn()) {
            return false;
        }
        dev.rixsclient.common.modules.ThemeModule t = theme();
        dev.rixsclient.common.ui.Fx.animated = t == null || t.embers();
        if (inWorld) {
            dev.rixsclient.common.ui.Fx.overlay(McRenderer.INSTANCE, width, height);
        } else {
            dev.rixsclient.common.ui.Fx.background(McRenderer.INSTANCE, width, height, 1f);
        }
        return true;
    }

    public static void drawButton(
            int x, int y, int w, int h, String label, boolean enabled, float hover) {
        dev.rixsclient.common.ui.Fx.button(
                McRenderer.INSTANCE, x, y, w, h, null, false, enabled, hover);
    }

    public static void drawButtonLabel(
            int x, int y, int w, int h, String label, boolean enabled, float hover) {
        dev.rixsclient.common.ui.Fx.buttonLabel(
                McRenderer.INSTANCE, x, y, w, h, label, false, enabled, hover);
    }

    /** Fundo do Rixs dentro da área da lista e um painel translúcido por cima. */
    public static void listBackground(int x1, int y1, int x2, int y2) {
        if (!styledBackgroundOn()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        Window w = new Window(mc);
        McRenderer r = McRenderer.INSTANCE;
        r.scissor(x1, y1, x2 - x1, y2 - y1);
        dev.rixsclient.common.ui.Fx.background(
                r, (float) w.getScaledWidth(), (float) w.getScaledHeight(), 1f);
        r.endScissor();
        listPanel(x1, y1, x2, y2);
    }

    /** Painel translúcido no lugar da terra das listas. */
    public static void listPanel(int x1, int y1, int x2, int y2) {
        McRenderer.INSTANCE.fillRect(x1, y1, x2 - x1, y2 - y1, 0x66050508);
        McRenderer.INSTANCE.fillGradient(x1, y1, x2 - x1, 6, 0x66000000, 0);
        McRenderer.INSTANCE.fillGradient(x1, y2 - 6, x2 - x1, 6, 0, 0x66000000);
    }

    /** Tela de abertura (no lugar da logo da Mojang). */
    public static void splash(int width, int height) {
        dev.rixsclient.common.ui.Fx.animated = false;
        McRenderer r = McRenderer.INSTANCE;
        r.fillRect(0, 0, width, height, 0xFF0B0C10);
        dev.rixsclient.common.ui.Rx.stripes(r, 0, 0, width, height, 9, 1, 0x05FFFFFF);
        float lh = Math.min(48, height / 6f);
        float lw = lh * 828f / 272f;
        r.drawGlow(width / 2f, height / 2f, lh * 2.2f, 0x33FF2E4D);
        r.drawImage("brand/wordmark", width / 2f - lw / 2, height / 2f - lh / 2 - 8, lw, lh);
        float by = height / 2f + lh / 2 + 6;
        r.fillRect(width / 2f - 70, by, 140, 1, 0xFF26272F);
        dev.rixsclient.common.ui.Rx.slanted(r, width / 2f - 70, by - 1, 52, 3, 0xFFFF2E4D);
        dev.rixsclient.common.ui.Fx.animated = true;
    }

    private static final String[] TIPS = {
        "loading.tip1",
        "loading.tip2",
        "loading.tip3",
        "loading.tip4",
        "loading.tip5",
        "loading.tip6"
    };
    private static int tip = -1;
    private static long tipAt;

    /**
     * Tela de carregamento da Rixs (mundo, conexão, terreno): o "R/" com um brilho que varre na
     * diagonal, título em caixa alta, a tarefa atual, barra inclinada com a porcentagem e uma dica
     * embaixo.
     */
    public static void loading(int width, int height, String title, String task, int percent) {
        if (!styledBackgroundOn()) {
            return;
        }
        McRenderer r = McRenderer.INSTANCE;
        dev.rixsclient.common.modules.ThemeModule t = theme();
        dev.rixsclient.common.ui.Fx.animated = t == null || t.embers();
        dev.rixsclient.common.ui.Fx.background(r, width, height, 1f);
        float cx = width / 2f;
        float cy = height / 2f - 10;
        long now = System.currentTimeMillis();
        // Símbolo apagado + parte acesa que varre na diagonal.
        float s = Math.min(44, height / 6f);
        float sw = s * 233f / 256f;
        float sx = cx - sw / 2;
        float sy = cy - s - 6;
        r.drawImage("brand/symbol", sx, sy, sw, s, 0x40FFFFFF);
        float phase = (now % 1400L) / 1400f;
        float band = sx - s + (sw + 2 * s) * phase;
        r.scissor(band, sy, s * 0.6f, s);
        r.drawImage("brand/symbol", sx, sy, sw, s, 0xFFFFFFFF);
        r.endScissor();
        r.drawGlow(cx, sy + s / 2, s * 1.4f, 0x2AFF2E4D);
        // Textos.
        String head = title == null || title.isEmpty() ? "" : strip(title);
        String sub = task == null ? "" : strip(task);
        if (!head.isEmpty()) {
            String up = head.toUpperCase(java.util.Locale.ROOT);
            float tw = dev.rixsclient.common.ui.Fx.spacedWidth(r, up, 8, 2);
            dev.rixsclient.common.ui.Fx.drawSpaced(r, up, cx - tw / 2, cy + 4, 0xFFF4F5F8, 8, 2);
        }
        if (!sub.isEmpty()) {
            r.drawSmoothCentered(sub, cx, cy + 17, 0xFF8A8B96, 6.5f, false);
        }
        // Barra.
        float bw = Math.min(180, width * 0.5f);
        float by = cy + 30;
        r.fillRect(cx - bw / 2, by + 1, bw, 1, 0xFF26272F);
        if (percent >= 0) {
            float fw = bw * Math.min(100, percent) / 100f;
            dev.rixsclient.common.ui.Rx.slantedH(r, cx - bw / 2, by, fw, 3, 0xFFC4103A, 0xFFFF2E4D);
            String pc = Math.min(100, percent) + "%";
            r.drawSmooth(pc, cx + bw / 2 + 6, by - 2, 0xFFF4F5F8, 6, true);
        } else {
            // Sem porcentagem: um pedaço que corre de um lado pro outro.
            float seg = bw * 0.25f;
            float px = cx - bw / 2 + (bw - seg) * (0.5f + 0.5f * (float) Math.sin(now / 380.0));
            dev.rixsclient.common.ui.Rx.slantedH(r, px, by, seg, 3, 0x00FF2E4D, 0xFFFF2E4D);
        }
        // Dica (troca a cada 4 s) e marca no rodapé.
        if (tip < 0 || now - tipAt > 4000) {
            tip = (tip + 1) % TIPS.length;
            tipAt = now;
        }
        RixsCore core = RixsClientMod.core();
        if (core != null) {
            String label = core.lang().t("loading.tipLabel").toUpperCase(java.util.Locale.ROOT);
            String text = core.lang().t(TIPS[tip]);
            float lw = dev.rixsclient.common.ui.Fx.spacedWidth(r, label, 5.5f, 1.4f);
            float tw = r.smoothWidth(text, 6.5f, false);
            float total = lw + 8 + tw;
            float tx = cx - total / 2;
            float ty = height - 30;
            dev.rixsclient.common.ui.Rx.slash(r, tx - 6, ty + 3, 7, 1.5f, 0xFFFF2E4D);
            dev.rixsclient.common.ui.Fx.drawSpaced(r, label, tx, ty, 0xFFFF2E4D, 5.5f, 1.4f);
            r.drawSmooth(text, tx + lw + 8, ty - 0.5f, 0xFFB4B5BE, 6.5f, false);
        }
        r.drawImage("brand/wordtext", 12, height - 20, 10 * 527f / 272f * 1.0f, 10, 0x99FFFFFF);
        dev.rixsclient.common.ui.Fx.animated = true;
    }

    private static String strip(String s) {
        return s.replaceAll("§.", "");
    }

    // ------------------------------------------------------------ títulos e sliders das telas

    /** Texto da tela de conexão/terreno (desenhado na tela de carregamento). */
    public static String loadingText;

    /** Telas que viram a tela de carregamento da Rixs. */
    public static boolean isLoadingScreen(Object screen) {
        return screen instanceof net.minecraft.client.gui.screen.ConnectScreen
                || screen instanceof net.minecraft.client.gui.screen.DownloadingTerrainScreen
                || screen instanceof net.minecraft.client.gui.screen.ProgressScreen;
    }

    /** Título de tela do Minecraft/OptiFine na fonte da Rixs, com o corte embaixo. */
    public static void screenTitle(String text, int cx, int y) {
        McRenderer r = McRenderer.INSTANCE;
        String up = strip(text).toUpperCase(java.util.Locale.ROOT);
        float tw = dev.rixsclient.common.ui.Fx.spacedWidth(r, up, 8.5f, 2);
        dev.rixsclient.common.ui.Fx.drawSpaced(r, up, cx - tw / 2, y - 1, 0xFFF4F5F8, 8.5f, 2);
        dev.rixsclient.common.ui.Rx.slanted(r, cx - 14, y + 10, 28, 2, 0xFFFF2E4D);
    }

    /** Slider sendo desenhado agora (para trocar o marcador do Minecraft pelo da Rixs). */
    public static int[] sliderBox;

    /** Marcador do slider: preenchimento vermelho até ele e um bloco inclinado branco. */
    public static void sliderKnob(int knobX) {
        int[] b = sliderBox;
        McRenderer r = McRenderer.INSTANCE;
        float fill = knobX + 4 - b[0];
        r.fillGradientH(
                b[0] + 2, b[1] + b[3] - 3, Math.max(0, fill - 2), 1.5f, 0xFFC4103A, 0xFFFF2E4D);
        float kh = b[3] - 6;
        float kw = kh * dev.rixsclient.common.ui.Rx.SLANT + 4;
        dev.rixsclient.common.ui.Rx.slanted(r, knobX + 4 - kw / 2, b[1] + 3, kw, kh, 0xE6F4F5F8);
    }

    // ------------------------------------------------------------ mais mods

    public static dev.rixsclient.common.modules.QolModules.Freelook freelook() {
        dev.rixsclient.common.modules.QolModules.Freelook f =
                module("freelook", dev.rixsclient.common.modules.QolModules.Freelook.class);
        return f != null && f.active() ? f : null;
    }

    /** Movimento do mouse: com o Freelook ativo, gira só a câmera. */
    public static boolean freelookTurn(Object entity, float dYaw, float dPitch) {
        if (entity != MinecraftClient.getInstance().player) {
            return false;
        }
        dev.rixsclient.common.modules.QolModules.Freelook f = freelook();
        if (f == null) {
            return false;
        }
        f.turn(dYaw * 0.15f, -dPitch * 0.15f);
        return true;
    }

    private static boolean lastHitboxes;

    /** Liga/desliga as hitboxes do jogo conforme o módulo (só quando muda). */
    public static void syncHitboxes() {
        boolean want = module("hitboxes", dev.rixsclient.common.module.Module.class) != null;
        if (want != lastHitboxes) {
            lastHitboxes = want;
            MinecraftClient.getInstance().getEntityRenderManager().setRenderHitboxes(want);
        }
    }

    public static dev.rixsclient.common.modules.QolModules.BossBar bossBar() {
        return module("bossbar", dev.rixsclient.common.modules.QolModules.BossBar.class);
    }

    public static dev.rixsclient.common.modules.WorldModules.Scoreboard scoreboard() {
        return module("scoreboard", dev.rixsclient.common.modules.WorldModules.Scoreboard.class);
    }

    public static boolean noHurtCam() {
        return module("nohurtcam", dev.rixsclient.common.module.Module.class) != null;
    }

    /** Tirar o "zoom" do jogo ao correr, com velocidade ou com o arco? */
    public static boolean fixedFov() {
        dev.rixsclient.common.modules.QolModules.FovChanger f = fovChanger();
        return f != null && !f.dynamic();
    }

    public static boolean on(String id) {
        return module(id, dev.rixsclient.common.module.Module.class) != null;
    }

    public static dev.rixsclient.common.modules.QolModules.OldAnimations oldAnimations() {
        return module(
                "oldanimations", dev.rixsclient.common.modules.QolModules.OldAnimations.class);
    }

    public static dev.rixsclient.common.modules.QolModules.Particles particles() {
        return module("particles", dev.rixsclient.common.modules.QolModules.Particles.class);
    }

    /** Cor do flash de dano (componente 0-3 = R, G, B, A), ou o valor original. */
    public static float hitColor(int component, float vanilla) {
        dev.rixsclient.common.modules.QolModules.HitColor h =
                module("hitcolor", dev.rixsclient.common.modules.QolModules.HitColor.class);
        if (h == null) {
            return vanilla;
        }
        int c = h.argb(System.currentTimeMillis());
        int shift = component == 0 ? 16 : component == 1 ? 8 : component == 2 ? 0 : 24;
        return ((c >>> shift) & 0xFF) / 255f;
    }

    /** Caixa preenchida (contorno de bloco com preenchimento). */
    public static void fillBox(net.minecraft.util.math.Box b) {
        dev.rixsclient.common.modules.WorldModules.BlockOutline o =
                module(
                        "blockoutline",
                        dev.rixsclient.common.modules.WorldModules.BlockOutline.class);
        int argb = o == null ? 0 : o.fill(System.currentTimeMillis());
        if (argb == 0) {
            return;
        }
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float bl = (argb & 0xFF) / 255f;
        float a = ((argb >>> 24) & 0xFF) / 255f;
        com.mojang.blaze3d.platform.GlStateManager.disableCull();
        net.minecraft.client.render.Tessellator tes =
                net.minecraft.client.render.Tessellator.getInstance();
        net.minecraft.client.render.BufferBuilder buf = tes.getBuffer();
        buf.begin(
                org.lwjgl.opengl.GL11.GL_QUADS,
                net.minecraft.client.render.VertexFormats.POSITION_COLOR);
        double[][] f = {
            {
                b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.minX,
                b.minY, b.maxZ
            },
            {
                b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX,
                b.maxY, b.minZ
            },
            {
                b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX,
                b.minY, b.minZ
            },
            {
                b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.minX,
                b.maxY, b.maxZ
            },
            {
                b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.minX,
                b.maxY, b.minZ
            },
            {
                b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.maxX,
                b.minY, b.maxZ
            }
        };
        for (double[] q : f) {
            for (int i = 0; i < 12; i += 3) {
                buf.vertex(q[i], q[i + 1], q[i + 2]).color(r, g, bl, a).next();
            }
        }
        tes.draw();
        com.mojang.blaze3d.platform.GlStateManager.enableCull();
    }

    // Efeitos de pós-processamento (Motion Blur e Menu Blur).
    private static String activeShader;

    private static void syncShader() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.gameRenderer == null || mc.world == null) {
            activeShader = null;
            return;
        }
        String want = null;
        boolean menu =
                mc.currentScreen != null
                        && !(mc.currentScreen
                                instanceof net.minecraft.client.gui.screen.ChatScreen);
        if (menu && on("menublur")) {
            want = "shaders/post/blur.json";
        } else if (!menu && on("motionblur")) {
            want = "shaders/post/phosphor.json";
        }
        if (want == null ? activeShader == null : want.equals(activeShader)) {
            return;
        }
        try {
            if (want == null) {
                if (mc.gameRenderer.getShader() != null) {
                    mc.gameRenderer.disableShader();
                }
            } else {
                ((dev.rixsclient.mc189.mixin.GameRendererInvoker) mc.gameRenderer)
                        .rixs$loadShader(new net.minecraft.util.Identifier(want));
            }
            activeShader = want;
        } catch (Throwable t) {
            activeShader = want; // sem suporte a shaders: não tenta de novo a cada tick
        }
    }

    public static int glintColor(int vanilla) {
        dev.rixsclient.common.modules.QolModules.GlintColor g =
                module("glintcolor", dev.rixsclient.common.modules.QolModules.GlintColor.class);
        return g == null ? vanilla : g.argb(System.currentTimeMillis());
    }

    /** Ping em número no Tab. Devolve false para deixar as barrinhas. */
    public static boolean pingTab(int width, int x, int y, int latency) {
        if (module("pingtab", dev.rixsclient.common.module.Module.class) == null) {
            return false;
        }
        String text = latency + "ms";
        float w = McRenderer.INSTANCE.textWidth(text);
        int color = dev.rixsclient.common.modules.QolModules.PingTab.color(latency);
        McRenderer.INSTANCE.push();
        McRenderer.INSTANCE.translate(x + width - 1 - w * 0.75f, y + 1.5f);
        McRenderer.INSTANCE.scale(0.75f);
        McRenderer.INSTANCE.drawText(text, 0, 0, color, true);
        McRenderer.INSTANCE.pop();
        return true;
    }

    /** Durabilidade sobre o item da hotbar. */
    public static void durability(int slot, int x, int y) {
        dev.rixsclient.common.modules.QolModules.Durability d =
                module("durability", dev.rixsclient.common.modules.QolModules.Durability.class);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (d == null || mc.player == null) {
            return;
        }
        net.minecraft.item.ItemStack stack = mc.player.inventory.main[slot];
        if (stack == null || !stack.isDamageable()) {
            return;
        }
        String text = d.text(stack.getDamage(), stack.getMaxDamage());
        if (text == null) {
            return;
        }
        int color =
                dev.rixsclient.common.modules.QolModules.Durability.color(
                        stack.getDamage(), stack.getMaxDamage());
        float w = McRenderer.INSTANCE.textWidth(text) * 0.6f;
        McRenderer.INSTANCE.push();
        McRenderer.INSTANCE.translate(x + 8 - w / 2, y - 5);
        McRenderer.INSTANCE.scale(0.6f);
        McRenderer.INSTANCE.drawText(text, 0, 0, color, true);
        McRenderer.INSTANCE.pop();
    }

    public static dev.rixsclient.common.modules.QolModules.Waypoints waypoints() {
        return module("waypoints", dev.rixsclient.common.modules.QolModules.Waypoints.class);
    }

    // ------------------------------------------------------------ Modo Turbo

    public static dev.rixsclient.common.modules.TurboModule turbo() {
        return module("turbo", dev.rixsclient.common.modules.TurboModule.class);
    }

    /** Baú/placa/cabeça longe demais para desenhar (Turbo)? */
    public static boolean blockEntityTooFar(net.minecraft.block.entity.BlockEntity be) {
        dev.rixsclient.common.modules.TurboModule t = turbo();
        if (t == null || t.blockEntityDistance() <= 0) {
            return false;
        }
        net.minecraft.entity.Entity cam = MinecraftClient.getInstance().getCameraEntity();
        if (cam == null) {
            return false;
        }
        net.minecraft.util.math.BlockPos p = be.getPos();
        double dx = p.getX() + 0.5 - cam.x;
        double dy = p.getY() + 0.5 - cam.y;
        double dz = p.getZ() + 0.5 - cam.z;
        double max = t.blockEntityDistance();
        return dx * dx + dy * dy + dz * dz > max * max;
    }

    /** Mob longe demais para desenhar (Turbo)? Jogadores sempre aparecem. */
    public static boolean entityTooFar(
            net.minecraft.entity.Entity e, double camX, double camY, double camZ) {
        dev.rixsclient.common.modules.TurboModule t = turbo();
        if (t == null
                || t.entityDistance() <= 0
                || e instanceof net.minecraft.entity.player.PlayerEntity) {
            return false;
        }
        double dx = e.x - camX;
        double dy = e.y - camY;
        double dz = e.z - camZ;
        double max = t.entityDistance();
        return dx * dx + dy * dy + dz * dz > max * max;
    }

    public static boolean noWeather() {
        dev.rixsclient.common.modules.TurboModule t = turbo();
        return t != null && t.noWeather();
    }

    /** Prévia do seu personagem nas telas do Rixs (precisa de um mundo aberto). */
    public static boolean drawPlayer(float x, float y, float size, float mouseX, float mouseY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return false;
        }
        int ix = Math.round(x);
        int iy = Math.round(y);
        net.minecraft.client.gui.screen.ingame.SurvivalInventoryScreen.renderEntity(
                ix, iy, Math.round(size), ix - mouseX, iy - size * 1.6f - mouseY, mc.player);
        return true;
    }

    public static String aura(Object player) {
        RixsCore core = RixsClientMod.core();
        return core == null || !isLocal(player) ? null : core.cosmetics().aura();
    }
}
