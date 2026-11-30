package dev.rixsclient.mc189;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.rixsclient.render.Renderer2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/** Desenho 2D da RixsUI com as ferramentas da 1.8.9. */
final class McRenderer implements Renderer2D {
    static final McRenderer INSTANCE = new McRenderer();
    private static final Identifier INVENTORY =
            new Identifier("textures/gui/container/inventory.png");

    private McRenderer() {}

    private static TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    private static void fill(float x1, float y1, float x2, float y2, int argb) {
        int a = Math.round(x1);
        int b = Math.round(y1);
        int c = Math.round(x2);
        int d = Math.round(y2);
        if (c > a && d > b) {
            DrawableHelper.fill(a, b, c, d, argb);
        }
    }

    @Override
    public void fillRect(float x, float y, float width, float height, int argb) {
        fill(x, y, x + width, y + height, argb);
    }

    @Override
    public void fillRoundedRect(
            float x, float y, float width, float height, float radius, int argb) {
        float r = Math.min(radius, Math.min(width, height) / 2f);
        int ri = (int) Math.floor(r);
        if (ri < 1) {
            fillRect(x, y, width, height, argb);
            return;
        }
        fill(x, y + ri, x + width, y + height - ri, argb);
        for (int i = 0; i < ri; i++) {
            double dy = ri - i - 0.5;
            float dx = (float) (ri - Math.sqrt(Math.max(0, ri * ri - dy * dy)));
            fill(x + dx, y + i, x + width - dx, y + i + 1, argb);
            fill(x + dx, y + height - i - 1, x + width - dx, y + height - i, argb);
        }
    }

    @Override
    public float drawText(String text, float x, float y, int argb, boolean shadow) {
        if (font() == null) {
            return 0; // fonte ainda não carregou (tela de abertura)
        }
        GlStateManager.enableBlend();
        font().draw(text, x, y, argb, shadow);
        return font().getStringWidth(text);
    }

    @Override
    public float textWidth(String text) {
        return font() == null ? text.length() * 6 : font().getStringWidth(text);
    }

    @Override
    public float fontHeight() {
        return font() == null ? 9 : font().fontHeight;
    }

    @Override
    public void push() {
        GlStateManager.pushMatrix();
    }

    @Override
    public void pop() {
        GlStateManager.popMatrix();
    }

    @Override
    public void translate(float x, float y) {
        GlStateManager.translate(x, y, 0f);
    }

    @Override
    public void scale(float factor) {
        GlStateManager.scale(factor, factor, 1f);
    }

    @Override
    public void drawItem(Object itemHandle, float x, float y) {
        if (!(itemHandle instanceof ItemStack)) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.enableRescaleNormal();
        DiffuseLighting.enableNormally();
        MinecraftClient.getInstance()
                .getItemRenderer()
                .renderInGuiWithOverrides((ItemStack) itemHandle, Math.round(x), Math.round(y));
        DiffuseLighting.disable();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }

    @Override
    public void drawImage(String id, float x, float y, float width, float height) {
        drawImage(id, x, y, width, height, 0xFFFFFFFF);
    }

    @Override
    public void drawImage(String id, float x, float y, float width, float height, int argb) {
        Identifier texture = Textures.get(id);
        if (texture == null) {
            return;
        }
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        MinecraftClient.getInstance().getTextureManager().bindTexture(texture);
        // Imagens da interface reduzidas ficam lisas com filtro linear.
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        texturedQuad(x, y, width, height, argb);
    }

    private static void texturedQuad(float x, float y, float w, float h, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        GlStateManager.enableTexture();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        buf.vertex(x, y + h, 0).texture(0, 1).color(r, g, b, a).next();
        buf.vertex(x + w, y + h, 0).texture(1, 1).color(r, g, b, a).next();
        buf.vertex(x + w, y, 0).texture(1, 0).color(r, g, b, a).next();
        buf.vertex(x, y, 0).texture(0, 0).color(r, g, b, a).next();
        tes.draw();
    }

    /** Quadrilátero com uma cor por canto (topo-esq., topo-dir., baixo-dir., baixo-esq.). */
    private static void colorQuad(
            float x, float y, float w, float h, int tl, int tr, int br, int bl) {
        GlStateManager.disableTexture();
        GlStateManager.enableBlend();
        GlStateManager.disableAlphaTest();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
        vertex(buf, x, y + h, bl);
        vertex(buf, x + w, y + h, br);
        vertex(buf, x + w, y, tr);
        vertex(buf, x, y, tl);
        tes.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlphaTest();
        GlStateManager.enableTexture();
    }

    private static void vertex(BufferBuilder buf, float x, float y, int c) {
        buf.vertex(x, y, 0)
                .color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, (c >>> 24) & 0xFF)
                .next();
    }

    @Override
    public void fillGradient(float x, float y, float width, float height, int top, int bottom) {
        colorQuad(x, y, width, height, top, top, bottom, bottom);
    }

    @Override
    public void fillGradientH(float x, float y, float width, float height, int left, int right) {
        colorQuad(x, y, width, height, left, right, right, left);
    }

    private static final int GLOW_SEGMENTS = 40;

    /** Luz radial suave: anel interno (forte) e externo (some até zero), em geometria. */
    @Override
    public void drawGlow(float cx, float cy, float radius, int argb) {
        int a = (argb >>> 24) & 0xFF;
        if (a == 0 || radius <= 0) {
            return;
        }
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        GlStateManager.disableTexture();
        GlStateManager.enableBlend();
        GlStateManager.disableAlphaTest();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_TRIANGLES, VertexFormats.POSITION_COLOR);
        float[] radii = {0f, radius * 0.25f, radius * 0.55f, radius};
        int[] alphas = {a, Math.round(a * 0.6f), Math.round(a * 0.18f), 0};
        for (int i = 0; i < GLOW_SEGMENTS; i++) {
            double t0 = Math.PI * 2 * i / GLOW_SEGMENTS;
            double t1 = Math.PI * 2 * (i + 1) / GLOW_SEGMENTS;
            float c0 = (float) Math.cos(t0);
            float s0 = (float) Math.sin(t0);
            float c1 = (float) Math.cos(t1);
            float s1 = (float) Math.sin(t1);
            for (int ring = 0; ring < 3; ring++) {
                float ri = radii[ring];
                float ro = radii[ring + 1];
                int ai = alphas[ring];
                int ao = alphas[ring + 1];
                buf.vertex(cx + c0 * ri, cy + s0 * ri, 0).color(r, g, b, ai).next();
                buf.vertex(cx + c0 * ro, cy + s0 * ro, 0).color(r, g, b, ao).next();
                buf.vertex(cx + c1 * ro, cy + s1 * ro, 0).color(r, g, b, ao).next();
                buf.vertex(cx + c0 * ri, cy + s0 * ri, 0).color(r, g, b, ai).next();
                buf.vertex(cx + c1 * ro, cy + s1 * ro, 0).color(r, g, b, ao).next();
                buf.vertex(cx + c1 * ri, cy + s1 * ri, 0).color(r, g, b, ai).next();
            }
        }
        tes.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableAlphaTest();
        GlStateManager.enableTexture();
    }

    @Override
    public void scissor(float x, float y, float width, float height) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int sf = new net.minecraft.client.util.Window(mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(
                Math.round(x * sf),
                Math.round(mc.height - (y + height) * sf),
                Math.max(0, Math.round(width * sf)),
                Math.max(0, Math.round(height * sf)));
    }

    @Override
    public void endScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override
    public void drawEffectIcon(int iconIndex, float x, float y) {
        if (iconIndex < 0) {
            return;
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableBlend();
        MinecraftClient.getInstance().getTextureManager().bindTexture(INVENTORY);
        DrawableHelper.drawTexture(
                Math.round(x),
                Math.round(y),
                iconIndex % 8 * 18,
                198 + iconIndex / 8 * 18,
                18,
                18,
                256,
                256);
    }

    @Override
    public float drawSmooth(String text, float x, float y, int argb, float size, boolean bold) {
        SmoothFont f = SmoothFont.get(bold);
        if (f == null || MinecraftClient.getInstance().getTextureManager() == null) {
            return Renderer2D.super.drawSmooth(text, x, y, argb, size, bold);
        }
        return f.draw(text, x, y, argb, size, false);
    }

    @Override
    public float smoothWidth(String text, float size, boolean bold) {
        SmoothFont f = SmoothFont.get(bold);
        return f == null ? Renderer2D.super.smoothWidth(text, size, bold) : f.width(text, size);
    }

    private static final java.util.Map<String, int[]> SIZES = new java.util.HashMap<>();

    /** Tamanho (largura, altura) de uma textura do mod. */
    private static int[] size(String id) {
        int[] sz = SIZES.get(id);
        if (sz == null) {
            sz = new int[] {64, 64};
            try (java.io.InputStream in =
                    McRenderer.class.getResourceAsStream(
                            "/assets/rixsclient/textures/" + id + ".png")) {
                if (in != null) {
                    java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(in);
                    sz = new int[] {img.getWidth(), img.getHeight()};
                }
            } catch (Exception ignored) {
                // tamanho padrão
            }
            SIZES.put(id, sz);
        }
        return sz;
    }

    @Override
    public void drawNineSlice(
            String id,
            float x,
            float y,
            float width,
            float height,
            float srcCorner,
            float corner,
            int argb) {
        Identifier texture = Textures.get(id);
        if (texture == null) {
            Renderer2D.super.drawNineSlice(id, x, y, width, height, srcCorner, corner, argb);
            return;
        }
        int[] sz = size(id);
        float c = Math.min(corner, Math.min(width, height) / 2f);
        float tu = srcCorner / sz[0];
        float tv = srcCorner / sz[1];
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableTexture();
        GlStateManager.color(1f, 1f, 1f, 1f);
        MinecraftClient.getInstance().getTextureManager().bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        float[] xs = {x, x + c, x + width - c, x + width};
        float[] ys = {y, y + c, y + height - c, y + height};
        float[] us = {0, tu, 1 - tu, 1};
        float[] vs = {0, tv, 1 - tv, 1};
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                buf.vertex(xs[i], ys[j + 1], 0).texture(us[i], vs[j + 1]).color(r, g, b, a).next();
                buf.vertex(xs[i + 1], ys[j + 1], 0)
                        .texture(us[i + 1], vs[j + 1])
                        .color(r, g, b, a)
                        .next();
                buf.vertex(xs[i + 1], ys[j], 0).texture(us[i + 1], vs[j]).color(r, g, b, a).next();
                buf.vertex(xs[i], ys[j], 0).texture(us[i], vs[j]).color(r, g, b, a).next();
            }
        }
        tes.draw();
    }

    /** Desenha a textura que já está ligada (ex.: ícone de servidor). */
    public void drawImageBound(float x, float y, float width, float height) {
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        texturedQuad(x, y, width, height, 0xFFFFFFFF);
    }

    @Override
    public void drawImageRegion(
            String id, float x, float y, float w, float h, float u0, float v0, float u1, float v1) {
        Identifier texture = Textures.get(id);
        if (texture == null) {
            return;
        }
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableTexture();
        GlStateManager.color(1f, 1f, 1f, 1f);
        MinecraftClient.getInstance().getTextureManager().bindTexture(texture);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        buf.vertex(x, y + h, 0).texture(u0, v1).color(1f, 1f, 1f, 1f).next();
        buf.vertex(x + w, y + h, 0).texture(u1, v1).color(1f, 1f, 1f, 1f).next();
        buf.vertex(x + w, y, 0).texture(u1, v0).color(1f, 1f, 1f, 1f).next();
        buf.vertex(x, y, 0).texture(u0, v0).color(1f, 1f, 1f, 1f).next();
        tes.draw();
    }

    @Override
    public void fillPoly(float[] xy, int[] colors) {
        int n = xy.length / 2;
        if (n < 3) {
            return;
        }
        GlStateManager.disableTexture();
        GlStateManager.enableBlend();
        GlStateManager.disableAlphaTest();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_TRIANGLES, VertexFormats.POSITION_COLOR);
        for (int i = 1; i + 1 < n; i++) {
            vtx(buf, xy, colors, 0);
            vtx(buf, xy, colors, i + 1);
            vtx(buf, xy, colors, i);
        }
        tes.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlphaTest();
        GlStateManager.enableTexture();
    }

    private static void vtx(BufferBuilder buf, float[] xy, int[] colors, int i) {
        int c = colors[Math.min(i, colors.length - 1)];
        buf.vertex(xy[i * 2], xy[i * 2 + 1], 0)
                .color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, (c >>> 24) & 0xFF)
                .next();
    }
}
