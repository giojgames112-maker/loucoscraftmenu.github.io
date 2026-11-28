package com.loucoscraft.menu.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Desenha o boneco do jogador (com a skin de PlayerSkins) andando, dentro de qualquer tela.
 * Usado na tela inicial e nas telas de carregamento.
 */
public final class WalkerRenderer {

    private static PlayerModel<LivingEntity> wideModel;
    private static PlayerModel<LivingEntity> slimModel;

    private WalkerRenderer() {
    }

    /**
     * @param x       posição horizontal dos pés, em pixels da tela
     * @param y       posição vertical dos pés, em pixels da tela
     * @param scale   tamanho (32 deixa o boneco com uns 55 pixels de altura)
     * @param yaw     direção do olhar: 0 = de frente; -90 = de lado, olhando para a direita; 90 = para a esquerda
     * @param swing   fase do balançar de pernas e braços (use o tempo em segundos vezes a velocidade)
     * @param pulling true = braços para trás e corpo inclinado, como quem arrasta algo pela corda
     */
    public static void render(GuiGraphics graphics, float x, float y, float scale, float yaw, float swing,
                              boolean pulling) {
        if (wideModel == null) {
            wideModel = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            slimModel = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        PlayerModel<LivingEntity> m = PlayerSkins.isSlim() ? slimModel : wideModel;

        // Animação de caminhada (mesma fórmula do jogo)
        m.head.xRot = 0f;
        m.head.yRot = 0f;
        m.body.xRot = 0f;
        m.rightLeg.xRot = Mth.cos(swing) * 1.4f;
        m.leftLeg.xRot = Mth.cos(swing + (float) Math.PI) * 1.4f;
        if (pulling) {
            // Braços para trás (segurando uma corda que arrasta algo), com um balanço leve de esforço
            float effort = Mth.sin(swing) * 0.08f;
            m.rightArm.xRot = 0.7f + effort;
            m.leftArm.xRot = 0.7f - effort;
            m.body.xRot = 0.12f; // inclina o corpo um pouco para frente, fazendo força
        } else {
            m.rightArm.xRot = Mth.cos(swing + (float) Math.PI);
            m.leftArm.xRot = Mth.cos(swing);
        }
        // Camadas externas da skin (chapéu, jaqueta, mangas, calça) copiam as partes de base
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftPants.copyFrom(m.leftLeg);
        m.rightPants.copyFrom(m.rightLeg);

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 100f);
        pose.scale(scale, scale, -scale);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0f, -1.501f, 0f);

        RenderSystem.enableDepthTest();
        Lighting.setupForEntityInInventory();
        VertexConsumer consumer = graphics.bufferSource().getBuffer(m.renderType(PlayerSkins.texture()));
        m.renderToBuffer(pose, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        graphics.flush();
        pose.popPose();
        Lighting.setupFor3DItems();
    }
}
