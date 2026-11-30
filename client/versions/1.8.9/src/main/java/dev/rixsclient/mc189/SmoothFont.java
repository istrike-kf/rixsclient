package dev.rixsclient.mc189;

import com.mojang.blaze3d.platform.GlStateManager;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/**
 * Fonte suave (TTF) para as telas do Rixs: as letras são desenhadas uma vez num atlas com o AWT e
 * depois viram quadrinhos com filtro linear. Entende os códigos de cor "§".
 */
public final class SmoothFont {
    private static final int RENDER_SIZE = 40;
    private static final String EXTRA = "…●✓✕⚙→←↑↓•“”‘’–—";
    private static final int[] MC_COLORS = {
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };

    private static SmoothFont regular;
    private static SmoothFont bold;
    private static boolean failed;

    private final Identifier texture;
    private final int atlasW;
    private final int atlasH;
    private final java.util.Map<Character, float[]> glyphs =
            new java.util.HashMap<>(); // {u,v,w,h,adv}
    private final float ascent;
    private final float lineHeight;

    private SmoothFont(String file, String id) throws Exception {
        Font font;
        try (InputStream in =
                SmoothFont.class.getResourceAsStream("/assets/rixsclient/fonts/" + file)) {
            font = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont((float) RENDER_SIZE);
        }
        StringBuilder chars = new StringBuilder();
        for (char c = 32; c < 256; c++) {
            chars.append(c);
        }
        chars.append(EXTRA);
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pg = probe.createGraphics();
        pg.setFont(font);
        FontMetrics fm = pg.getFontMetrics();
        int cellH = fm.getHeight() + 2;
        atlasW = 1024;
        int x = 0;
        int y = 0;
        java.util.List<int[]> places = new java.util.ArrayList<>();
        for (int i = 0; i < chars.length(); i++) {
            char c = chars.charAt(i);
            int w =
                    Math.max(
                                    1,
                                    font.canDisplay(c)
                                            ? fm.charWidth(c)
                                            : pg.getFontMetrics(
                                                            new Font(
                                                                    "Dialog",
                                                                    Font.PLAIN,
                                                                    RENDER_SIZE))
                                                    .charWidth(c))
                            + 4;
            if (x + w > atlasW) {
                x = 0;
                y += cellH;
            }
            places.add(new int[] {c, x, y, w});
            x += w;
        }
        atlasH = Integer.highestOneBit(y + cellH) * 2;
        BufferedImage img = new BufferedImage(atlasW, atlasH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(
                RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setFont(font);
        g.setColor(Color.WHITE);
        // Símbolos que a Poppins não tem (✓, ✕, ⚙...) vêm de uma fonte do sistema.
        Font fallback = new Font("Dialog", font.getStyle(), RENDER_SIZE);
        for (int[] p : places) {
            char c = (char) p[0];
            g.setFont(font.canDisplay(c) ? font : fallback);
            g.drawString(String.valueOf(c), p[1] + 2, p[2] + fm.getAscent());
            glyphs.put(c, new float[] {p[1], p[2], p[3], cellH, p[3] - 4});
        }
        g.dispose();
        pg.dispose();
        ascent = fm.getAscent();
        lineHeight = cellH;
        texture =
                MinecraftClient.getInstance()
                        .getTextureManager()
                        .registerDynamicTexture(
                                "rixsclient_font_" + id, new NativeImageBackedTexture(img));
    }

    /** Fonte (regular ou negrito), ou nula se não carregou (usa a do jogo). */
    public static SmoothFont get(boolean isBold) {
        if (failed) {
            return null;
        }
        try {
            if (isBold) {
                if (bold == null) {
                    bold = new SmoothFont("poppins-semibold.ttf", "bold");
                }
                return bold;
            }
            if (regular == null) {
                regular = new SmoothFont("poppins-medium.ttf", "regular");
            }
            return regular;
        } catch (Throwable t) {
            failed = true;
            return null;
        }
    }

    /** Largura do texto no tamanho {@code size} (altura da letra em px da GUI). */
    public float width(String text, float size) {
        float s = size / RENDER_SIZE;
        float w = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                i++;
                continue;
            }
            float[] gl = glyphs.get(c);
            w += (gl == null ? glyphs.get('?')[4] : gl[4]) * s;
        }
        return w;
    }

    /** Desenha e devolve a largura. {@code y} é o topo da linha. */
    public float draw(String text, float x, float y, int argb, float size, boolean shadow) {
        if (shadow) {
            int a = (argb >>> 24) & 0xFF;
            drawRaw(text, x + size * 0.06f, y + size * 0.08f, (a * 2 / 5) << 24, size, true);
        }
        return drawRaw(text, x, y, argb, size, false);
    }

    private float drawRaw(String text, float x, float y, int argb, float size, boolean fixedColor) {
        float s = size / RENDER_SIZE;
        // A altura pedida é a das letras; o "topo" da célula fica um pouco acima.
        float top = y - (lineHeight - ascent) * s * 0.35f;
        MinecraftClient.getInstance().getTextureManager().bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.enableTexture();
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
        int a = (argb >>> 24) & 0xFF;
        if (a == 0) {
            a = 255;
        }
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        Tessellator tes = Tessellator.getInstance();
        BufferBuilder buf = tes.getBuffer();
        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                int code = "0123456789abcdef".indexOf(Character.toLowerCase(text.charAt(i + 1)));
                if (!fixedColor) {
                    if (code >= 0) {
                        int rgb = MC_COLORS[code];
                        r = (rgb >> 16) & 0xFF;
                        g = (rgb >> 8) & 0xFF;
                        b = rgb & 0xFF;
                    } else if (Character.toLowerCase(text.charAt(i + 1)) == 'r') {
                        r = (argb >> 16) & 0xFF;
                        g = (argb >> 8) & 0xFF;
                        b = argb & 0xFF;
                    }
                }
                i++;
                continue;
            }
            float[] gl = glyphs.get(c);
            if (gl == null) {
                gl = glyphs.get('?');
            }
            float u0 = gl[0] / atlasW;
            float v0 = gl[1] / atlasH;
            float u1 = (gl[0] + gl[2]) / atlasW;
            float v1 = (gl[1] + gl[3]) / atlasH;
            float x0 = cx - 2 * s;
            float x1 = x0 + gl[2] * s;
            float y1 = top + gl[3] * s;
            buf.vertex(x0, y1, 0).texture(u0, v1).color(r, g, b, a).next();
            buf.vertex(x1, y1, 0).texture(u1, v1).color(r, g, b, a).next();
            buf.vertex(x1, top, 0).texture(u1, v0).color(r, g, b, a).next();
            buf.vertex(x0, top, 0).texture(u0, v0).color(r, g, b, a).next();
            cx += gl[4] * s;
        }
        tes.draw();
        return cx - x;
    }
}
