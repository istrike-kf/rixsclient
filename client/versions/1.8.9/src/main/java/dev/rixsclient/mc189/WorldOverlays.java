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
