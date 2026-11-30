package dev.rixsclient.mc189;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.Entity;
import org.lwjgl.opengl.GL11;

/** Desenhos no mundo (depois das entidades): bordas de chunk. */
public final class WorldOverlays {
    private WorldOverlays() {}

    public static void render(float tickDelta) {
        // Sem a névoa do jogo (debaixo d'água ela apagaria os marcadores); depois volta como
        // estava.
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        GlStateManager.disableFog();
        renderWaypoints(tickDelta);
        renderChunkBorders(tickDelta);
        renderAura(tickDelta);
        if (fog) {
            GlStateManager.enableFog();
        }
    }

    /** Feixe e etiqueta (nome e distância) de cada waypoint do mundo atual. */
    private static void renderWaypoints(float tickDelta) {
        dev.rixsclient.common.modules.QolModules.Waypoints wp = Hooks.waypoints();
        MinecraftClient mc = MinecraftClient.getInstance();
        Entity cam = mc.getCameraEntity();
        if (wp == null || cam == null || mc.world == null) {
            return;
        }
        java.util.List<dev.rixsclient.common.modules.QolModules.Waypoints.Point> points = wp.here();
        if (points.isEmpty()) {
            return;
        }
        double camX = cam.prevTickX + (cam.x - cam.prevTickX) * tickDelta;
        double camY = cam.prevTickY + (cam.y - cam.prevTickY) * tickDelta;
        double camZ = cam.prevTickZ + (cam.z - cam.prevTickZ) * tickDelta;
        int argb = wp.argb(System.currentTimeMillis());
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        net.minecraft.client.render.entity.EntityRenderDispatcher erd = mc.getEntityRenderManager();
        for (dev.rixsclient.common.modules.QolModules.Waypoints.Point p : points) {
            double dx = p.x + 0.5 - camX;
            double dy = p.y - camY;
            double dz = p.z + 0.5 - camZ;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            // Longe demais: traz para perto (mesma direção) para continuar visível.
            double max = 48;
            double k = dist > max ? max / dist : 1;
            double x = dx * k;
            double y = dy * k;
            double z = dz * k;
            GlStateManager.pushMatrix();
            GlStateManager.disableTexture();
            GlStateManager.disableLighting();
            GlStateManager.disableDepthTest();
            GlStateManager.enableBlend();
            GlStateManager.blendFuncSeparate(770, 771, 1, 0);
            GL11.glLineWidth(3.0f);
            Tessellator tes = Tessellator.getInstance();
            BufferBuilder buf = tes.getBuffer();
            buf.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);
            buf.vertex(x, y, z).color(r, g, b, 0.9f).next();
            buf.vertex(x, y + 40 * k, z).color(r, g, b, 0f).next();
            tes.draw();
            GL11.glLineWidth(1.0f);
            GlStateManager.enableTexture();
            // Etiqueta virada para a câmera.
            GlStateManager.translate(x, y + 1.6 * Math.max(k, 0.4), z);
            GlStateManager.rotate(-erd.yaw, 0f, 1f, 0f);
            GlStateManager.rotate(erd.pitch, 1f, 0f, 0f);
            float scale = (float) (0.025 * Math.max(1, Math.min(dist, max) / 8));
            GlStateManager.scale(-scale, -scale, scale);
            String label = p.name + "  " + Math.round(dist) + "m";
            int w = mc.textRenderer.getStringWidth(label);
            net.minecraft.client.gui.DrawableHelper.fill(-w / 2 - 3, -3, w / 2 + 3, 10, 0x99000000);
            net.minecraft.client.gui.DrawableHelper.fill(
                    -w / 2 - 3, 10, w / 2 + 3, 11, argb | 0xFF000000);
            mc.textRenderer.draw(label, -w / 2, 0, 0xFFFFFFFF, false);
            GlStateManager.enableDepthTest();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
    }

    /** Aura: ícones girando em volta do seu personagem (visível na terceira pessoa). */
    private static void renderAura(float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Entity cam = mc.getCameraEntity();
        if (mc.player == null || cam == null || mc.options.perspective == 0) {
            return;
        }
        String aura = Hooks.aura(mc.player);
        if (aura == null) {
            return;
        }
        net.minecraft.util.Identifier tex = Textures.get("cos/aura_" + aura);
        if (tex == null) {
            return;
        }
        double camX = cam.prevTickX + (cam.x - cam.prevTickX) * tickDelta;
        double camY = cam.prevTickY + (cam.y - cam.prevTickY) * tickDelta;
        double camZ = cam.prevTickZ + (cam.z - cam.prevTickZ) * tickDelta;
        Entity p = mc.player;
        double px = p.prevTickX + (p.x - p.prevTickX) * tickDelta - camX;
        double py = p.prevTickY + (p.y - p.prevTickY) * tickDelta - camY;
        double pz = p.prevTickZ + (p.z - p.prevTickZ) * tickDelta - camZ;
        net.minecraft.client.render.entity.EntityRenderDispatcher erd = mc.getEntityRenderManager();
        long now = System.currentTimeMillis();
        int n = "orbita".equals(aura) ? 3 : 8;
        GlStateManager.pushMatrix();
        GlStateManager.enableTexture();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.alphaFunc(516, 0.003921569f);
        mc.gameRenderer.disableLightmap();
        mc.getTextureManager().bindTexture(tex);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        for (int i = 0; i < n; i++) {
            double t = now / 1000.0;
            double a = t * ("espiral".equals(aura) ? 2.4 : 1.2) + i * Math.PI * 2 / n;
            double h;
            double rad = 0.85;
            switch (aura) {
                case "espiral":
                    h = ((t * 0.6 + i / (double) n) % 1.0) * 2.1;
                    break;
                case "neve":
                case "fogo":
                    h = ((t * 0.4 + i * 0.137) % 1.0) * 2.0;
                    rad = 0.7 + 0.2 * Math.sin(i);
                    break;
                case "orbita":
                    h = 1.0 + Math.sin(a * 2) * 0.5;
                    rad = 0.95;
                    break;
                default:
                    h = 0.9 + Math.sin(t * 2 + i) * 0.35;
                    break;
            }
            double x = px + Math.cos(a) * rad;
            double z = pz + Math.sin(a) * rad;
            double y = py + h;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(-erd.yaw, 0f, 1f, 0f);
            GlStateManager.rotate(erd.pitch, 1f, 0f, 0f);
            float s = 0.22f;
            float alpha =
                    "fogo".equals(aura) || "neve".equals(aura) ? (float) (1 - h / 2.0) : 0.95f;
            Tessellator tes = Tessellator.getInstance();
            BufferBuilder buf = tes.getBuffer();
            buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            buf.vertex(-s, -s, 0).texture(0, 1).color(1f, 1f, 1f, alpha).next();
            buf.vertex(s, -s, 0).texture(1, 1).color(1f, 1f, 1f, alpha).next();
            buf.vertex(s, s, 0).texture(1, 0).color(1f, 1f, 1f, alpha).next();
            buf.vertex(-s, s, 0).texture(0, 0).color(1f, 1f, 1f, alpha).next();
            tes.draw();
            GlStateManager.popMatrix();
        }
        mc.gameRenderer.enableLightmap();
        GlStateManager.alphaFunc(516, 0.1f);
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    private static void renderChunkBorders(float tickDelta) {
        int argb = Hooks.chunkBorders();
        MinecraftClient mc = MinecraftClient.getInstance();
        Entity cam = mc.getCameraEntity();
        if (argb == 0 || cam == null || mc.world == null) {
            return;
        }
        double camX = cam.prevTickX + (cam.x - cam.prevTickX) * tickDelta;
        double camY = cam.prevTickY + (cam.y - cam.prevTickY) * tickDelta;
        double camZ = cam.prevTickZ + (cam.z - cam.prevTickZ) * tickDelta;
        int cx = ((int) Math.floor(cam.x)) >> 4 << 4;
        int cz = ((int) Math.floor(cam.z)) >> 4 << 4;
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;

        GlStateManager.pushMatrix();
        GlStateManager.disableTexture();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GL11.glLineWidth(2.0f);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);
        double y0 = 0 - camY;
        double y1 = 256 - camY;
        // Quatro cantos verticais e linhas horizontais a cada 2 blocos nas quatro faces.
        int[][] corners = {{0, 0}, {16, 0}, {0, 16}, {16, 16}};
        for (int[] c : corners) {
            double x = cx + c[0] - camX;
            double z = cz + c[1] - camZ;
            buf.vertex(x, y0, z).color(r, g, b, 1f).next();
            buf.vertex(x, y1, z).color(r, g, b, 1f).next();
        }
        int from = Math.max(0, (int) camY - 32) & ~1;
        int to = Math.min(256, (int) camY + 32);
        for (int y = from; y <= to; y += 2) {
            double yy = y - camY;
            double x0 = cx - camX;
            double x1 = cx + 16 - camX;
            double z0 = cz - camZ;
            double z1 = cz + 16 - camZ;
            float a = y % 16 == 0 ? 0.9f : 0.35f;
            line(buf, x0, yy, z0, x1, yy, z0, r, g, b, a);
            line(buf, x1, yy, z0, x1, yy, z1, r, g, b, a);
            line(buf, x1, yy, z1, x0, yy, z1, r, g, b, a);
            line(buf, x0, yy, z1, x0, yy, z0, r, g, b, a);
        }
        tes.draw();
        GL11.glLineWidth(1.0f);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture();
        GlStateManager.popMatrix();
    }

    private static void line(
            BufferBuilder buf,
            double x0,
            double y0,
            double z0,
            double x1,
            double y1,
            double z1,
            float r,
            float g,
            float b,
            float a) {
        buf.vertex(x0, y0, z0).color(r, g, b, a).next();
        buf.vertex(x1, y1, z1).color(r, g, b, a).next();
    }
}
