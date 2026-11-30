package dev.rixsclient.mc189;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.util.Identifier;

/** Chapéus e asas do Rixs Client (modelos originais), só no jogador local e só na sua tela. */
public final class CosmeticFeature implements FeatureRenderer<AbstractClientPlayerEntity> {
    private final PlayerEntityRenderer renderer;
    private final Models models = new Models();

    public CosmeticFeature(PlayerEntityRenderer renderer) {
        this.renderer = renderer;
    }

    /** Peças dos cosméticos (texturas 64x32). */
    static final class Models extends EntityModel {
        final ModelPart cartola;
        final ModelPart coroa;
        final ModelPart bone;
        final ModelPart aureola;
        final ModelPart chifres;
        final ModelPart leftWing;
        final ModelPart rightWing;

        Models() {
            textureWidth = 64;
            textureHeight = 32;
            cartola = new ModelPart(this, 0, 0);
            cartola.addCuboid(-5.5f, -9f, -5.5f, 11, 1, 11);
            ModelPart crown = new ModelPart(this, 0, 12);
            crown.addCuboid(-4f, -16f, -4f, 8, 7, 8);
            cartola.add(crown);

            coroa = new ModelPart(this, 0, 0);
            coroa.addCuboid(-4.5f, -10.5f, -4.5f, 9, 2, 9);
            float[][] spikes = {
                {-4.5f, -4.5f},
                {3.5f, -4.5f},
                {-4.5f, 3.5f},
                {3.5f, 3.5f},
                {-0.5f, -4.5f},
                {-0.5f, 3.5f},
                {-4.5f, -0.5f},
                {3.5f, -0.5f}
            };
            for (float[] s : spikes) {
                ModelPart spike = new ModelPart(this, 40, 0);
                spike.addCuboid(s[0], -12.5f, s[1], 1, 2, 1);
                coroa.add(spike);
            }

            bone = new ModelPart(this, 0, 0);
            bone.addCuboid(-4.5f, -10.5f, -4.5f, 9, 3, 9);
            ModelPart brim = new ModelPart(this, 0, 12);
            brim.addCuboid(-4f, -8.5f, -9.5f, 8, 1, 5);
            bone.add(brim);

            // Auréola: oito pedaços em anel acima da cabeça.
            aureola = new ModelPart(this, 0, 0);
            for (int i = 0; i < 8; i++) {
                ModelPart seg = new ModelPart(this, 0, 0);
                seg.addCuboid(-1.5f, 0f, 3.6f, 3, 1, 1);
                seg.posY = (float) (i * Math.PI / 4);
                seg.setPivot(0f, -13f, 0f);
                aureola.add(seg);
            }

            chifres = new ModelPart(this, 0, 0);
            for (int side = -1; side <= 1; side += 2) {
                ModelPart base = new ModelPart(this, 0, 0);
                base.addCuboid(-1f, -3f, -1f, 2, 3, 2);
                base.setPivot(side * 3f, -8f, -1f);
                base.posZ = side * 0.35f;
                ModelPart tip = new ModelPart(this, 0, 6);
                tip.addCuboid(-0.5f, -5f, -0.5f, 1, 2, 1);
                base.add(tip);
                chifres.add(base);
            }

            leftWing = new ModelPart(this, 0, 0);
            leftWing.addCuboid(0f, -2f, 0f, 14, 16, 1);
            leftWing.setPivot(1f, 1f, 2f);
            rightWing = new ModelPart(this, 0, 0);
            rightWing.mirror = true;
            rightWing.addCuboid(-14f, -2f, 0f, 14, 16, 1);
            rightWing.setPivot(-1f, 1f, 2f);
        }
    }

    @Override
    public void render(
            AbstractClientPlayerEntity player,
            float limbAngle,
            float limbDistance,
            float tickDelta,
            float age,
            float headYaw,
            float headPitch,
            float scale) {
        if (player.isInvisible()) {
            return;
        }
        String hat = Hooks.hat(player);
        String wings = Hooks.wings(player);
        if (hat != null) {
            renderHat(player, hat, scale);
        }
        if (wings != null) {
            renderWings(player, wings, limbDistance, age, scale);
        }
    }

    private static boolean bind(String path) {
        Identifier id = Textures.get(path);
        if (id == null) {
            return false;
        }
        MinecraftClient.getInstance().getTextureManager().bindTexture(id);
        return true;
    }

    private void renderHat(AbstractClientPlayerEntity player, String hat, float scale) {
        if (!bind("hat/" + hat)) {
            return;
        }
        ModelPart part;
        switch (hat) {
            case "coroa":
                part = models.coroa;
                break;
            case "bone":
                part = models.bone;
                break;
            case "aureola":
                part = models.aureola;
                break;
            case "chifres":
                part = models.chifres;
                break;
            default:
                part = models.cartola;
                break;
        }
        EntityModel.copyModelPart(renderer.getModel().head, part);
        GlStateManager.pushMatrix();
        GlStateManager.color(1f, 1f, 1f, 1f);
        if (player.isSneaking()) {
            GlStateManager.translate(0f, 0.2f, 0f);
        }
        boolean halo = part == models.aureola;
        if (halo) {
            // Flutua e gira devagar, sem sombra (brilha).
            long now = System.currentTimeMillis();
            part.posY = (now % 12000L) / 12000f * (float) (Math.PI * 2);
            GlStateManager.translate(0f, (float) Math.sin(now / 600.0) * 0.03f, 0f);
            GlStateManager.disableLighting();
            com.mojang.blaze3d.platform.GLX.gl13MultiTexCoord2f(
                    com.mojang.blaze3d.platform.GLX.lightmapTextureUnit, 240f, 240f);
        }
        part.render(scale);
        if (halo) {
            GlStateManager.enableLighting();
        }
        GlStateManager.popMatrix();
    }

    private void renderWings(
            AbstractClientPlayerEntity player,
            String wings,
            float limbDistance,
            float age,
            float scale) {
        if (!bind("wings/" + wings)) {
            return;
        }
        boolean moving = limbDistance > 0.1f;
        float speed = player.onGround ? (moving ? 0.25f : 0.1f) : 0.45f;
        if ("dragao".equals(wings)) {
            speed *= 0.7f;
        }
        float flap = (float) Math.sin(age * speed) * (player.onGround ? 0.12f : 0.35f);
        GlStateManager.pushMatrix();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableCull();
        if (player.isSneaking()) {
            GlStateManager.translate(0f, 0.2f, 0f);
            GlStateManager.rotate(28.6f, 1f, 0f, 0f);
        }
        models.leftWing.posX = 0.25f;
        models.leftWing.posY = -(0.55f + flap);
        models.rightWing.posX = 0.25f;
        models.rightWing.posY = 0.55f + flap;
        models.leftWing.render(scale);
        models.rightWing.render(scale);
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    @Override
    public boolean combineTextures() {
        return false;
    }
}
