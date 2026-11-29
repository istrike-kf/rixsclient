package dev.rixsclient.mc189;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.rixsclient.render.Renderer2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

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
        GlStateManager.enableBlend();
        font().draw(text, x, y, argb, shadow);
        return font().getStringWidth(text);
    }

    @Override
    public float textWidth(String text) {
        return font().getStringWidth(text);
    }

    @Override
    public float fontHeight() {
        return font().fontHeight;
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
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableBlend();
        Identifier texture = Textures.get(id);
        if (texture == null) {
            return;
        }
        MinecraftClient.getInstance().getTextureManager().bindTexture(texture);
        int w = Math.round(width);
        int h = Math.round(height);
        DrawableHelper.drawTexture(Math.round(x), Math.round(y), 0, 0, w, h, w, h);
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
}
