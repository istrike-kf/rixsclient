package dev.rixsclient.mc189.mixin;

import dev.rixsclient.common.modules.EmoteModule;
import dev.rixsclient.mc189.RixsClientMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emotes: depois do jogo posicionar o modelo, aplica a pose do emote (só no seu personagem). */
@Mixin(PlayerEntityModel.class)
public abstract class EmotePoseMixin {
    /** Pontos de giro de antes do emote (para voltar quando ele acabar). */
    @Unique private float[] rixs$base;

    @Unique private boolean rixs$moved;

    @Inject(
            method = "setAngles(FFFFFFLnet/minecraft/entity/Entity;)V",
            at = @At("TAIL"),
            require = 0)
    private void rixs$emote(
            float a, float b, float c, float d, float e, float f, Entity entity, CallbackInfo ci) {
        if (entity != MinecraftClient.getInstance().player || RixsClientMod.core() == null) {
            return;
        }
        PlayerEntityModel m = (PlayerEntityModel) (Object) this;
        ModelPart[] parts = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        EmoteModule em = RixsClientMod.core().emotes();
        float[] p =
                em == null || em.current() == null
                        ? null
                        : EmoteModule.pose(em.current(), em.time(), null);
        float[] off = p == null ? null : EmoteModule.offsets(em.current(), em.time());
        if (off == null) {
            // Sem deslocamento: devolve os pontos de giro e guarda os atuais como base.
            if (rixs$moved && rixs$base != null) {
                for (int i = 0; i < parts.length; i++) {
                    if (i != 2 && i != 3) {
                        parts[i].pivotX = rixs$base[i * 3];
                        parts[i].pivotZ = rixs$base[i * 3 + 2];
                    }
                    if (i == 1) {
                        parts[i].pivotY = rixs$base[i * 3 + 1];
                    }
                }
                rixs$moved = false;
            }
            if (rixs$base == null) {
                rixs$base = new float[18];
            }
            for (int i = 0; i < parts.length; i++) {
                rixs$base[i * 3] = parts[i].pivotX;
                rixs$base[i * 3 + 1] = parts[i].pivotY;
                rixs$base[i * 3 + 2] = parts[i].pivotZ;
            }
        } else if (rixs$base != null) {
            for (int i = 0; i < parts.length; i++) {
                parts[i].pivotX = rixs$base[i * 3] + off[i * 3];
                parts[i].pivotY = rixs$base[i * 3 + 1] + off[i * 3 + 1];
                parts[i].pivotZ = rixs$base[i * 3 + 2] + off[i * 3 + 2];
            }
            rixs$moved = true;
        }
        if (p == null) {
            return;
        }
        for (int i = 0; i < parts.length; i++) {
            parts[i].posX = p[i * 3];
            parts[i].posY = p[i * 3 + 1];
            parts[i].posZ = p[i * 3 + 2];
        }
        EntityModel.copyModelPart(m.head, m.hat);
        EntityModel.copyModelPart(m.rightArm, m.rightSleeve);
        EntityModel.copyModelPart(m.leftArm, m.leftSleeve);
        EntityModel.copyModelPart(m.rightLeg, m.rightPants);
        EntityModel.copyModelPart(m.leftLeg, m.leftPants);
        EntityModel.copyModelPart(m.body, m.jacket);
    }
}
