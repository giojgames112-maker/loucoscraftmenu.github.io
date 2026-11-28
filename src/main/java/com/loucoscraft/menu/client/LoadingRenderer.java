package com.loucoscraft.menu.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Desenho das telas de carregamento. São dois visuais diferentes:
 *
 * 1) Geração do mundo (tem porcentagem real): SÓ o boneco puxando a barra de progresso, sem portal.
 *    -> renderProgress()
 * 2) "Entrando no mundo" e "Carregando terreno" (só espera, sem porcentagem): SOMENTE o portal animado
 *    (entrada-mundos.mp4), sem texto, sem boneco e sem barra.
 *    -> renderPortal(), com startPortal()/stopPortal() para ligar e desligar a animação
 *
 * Quadros do portal em assets/loucoscraft_menu/textures/gui/loading/frame_0001.jpg, ...
 * O FPS abaixo precisa ser o mesmo usado ao gerar os quadros com o ffmpeg (fps=15).
 * A animação toca para frente e para trás (vai-e-volta), para o loop não ter "corte" na emenda.
 */
public final class LoadingRenderer {

    private static final FrameAnimation PORTAL =
            new FrameAnimation("textures/gui/loading/frame_%04d.jpg", 15, true, "loading_portal");

    // ----- Ajustes visuais da tela da barra (mexa aqui) -----
    private static final float WALKER_SCALE = 26f;       // tamanho do boneco
    private static final float WALKER_LIMB_SPEED = 9f;   // velocidade das pernas
    private static final int BAR_MAX_WIDTH = 520;        // largura máxima da barra
    private static final int BAR_MARGIN = 60;            // distância mínima das bordas da janela
    private static final int BAR_HEIGHT = 10;
    private static final int COLOR_BAR = 0xFFF2A93B;       // âmbar
    private static final int COLOR_BAR_SHADE = 0xFFB87A1E; // parte de baixo da barra
    private static final int COLOR_BAR_SHINE = 0x33FFFFFF; // listras que correm pela barra
    private static final int COLOR_ROPE = 0xFFD9C9A3;
    private static final int COLOR_RAIL = 0x66FFFFFF;      // trilho: o caminho que a barra ainda vai percorrer
    private static final int COLOR_BG_TOP = 0xFF0B0716;    // fundo escuro em degradê (roxo bem escuro)
    private static final int COLOR_BG_BOTTOM = 0xFF1D1233;

    private LoadingRenderer() {
    }

    // ------------------------------------------------------------------
    // 1) Geração do mundo: boneco puxando a barra
    // ------------------------------------------------------------------

    /**
     * @param progress de 0 a 1 (o progresso real da geração)
     * @param label    texto acima do boneco
     */
    public static void renderProgress(GuiGraphics graphics, int width, int height, float progress, Component label) {
        Font font = Minecraft.getInstance().font;
        float time = (System.currentTimeMillis() % 1_000_000L) / 1000f;

        graphics.fillGradient(0, 0, width, height, COLOR_BG_TOP, COLOR_BG_BOTTOM);

        // ----- Geometria: tudo centralizado na tela -----
        int barWidth = Math.min(BAR_MAX_WIDTH, width - BAR_MARGIN * 2);
        int barLeft = (width - barWidth) / 2;
        int groundY = height / 2 + 30; // "chão" onde ficam os pés do boneco e a barra

        float shown = Mth.clamp(progress, 0f, 1f);
        float walkerX = barLeft + barWidth * shown;
        int ropeEndX = Math.round(walkerX) - 12;    // onde as mãos seguram a corda
        int ropeEndY = groundY - 22;
        int barFrontX = Math.round(walkerX) - 22;   // ponta da frente da barra puxada

        // ----- Trilho (o caminho todo) -----
        graphics.fill(barLeft, groundY, barLeft + barWidth, groundY + 2, COLOR_RAIL);

        // ----- Barra puxada (do início até o boneco) -----
        if (barFrontX > barLeft) {
            int top = groundY - BAR_HEIGHT;
            graphics.fill(barLeft, top, barFrontX, groundY, COLOR_BAR);
            graphics.fill(barLeft, groundY - 3, barFrontX, groundY, COLOR_BAR_SHADE);
            // Listras que correm pela barra
            int shift = (int) (time * 24f) % 24;
            for (int x = barLeft - 24 + shift; x < barFrontX; x += 24) {
                int from = Math.max(x, barLeft);
                int to = Math.min(x + 8, barFrontX);
                if (to > from) {
                    graphics.fill(from, top, to, groundY - 3, COLOR_BAR_SHINE);
                }
            }
            // Corda: da ponta da barra até as mãos
            drawLine(graphics, barFrontX, groundY - BAR_HEIGHT / 2, ropeEndX, ropeEndY, COLOR_ROPE);
        }

        // ----- Boneco puxando (de lado, olhando para a direita, braços para trás segurando a corda) -----
        WalkerRenderer.render(graphics, walkerX, groundY, WALKER_SCALE, -90f, time * WALKER_LIMB_SPEED, true);

        // ----- Textos -----
        graphics.drawCenteredString(font, label, width / 2, groundY - 78, 0xFFFFFFFF);
        graphics.drawCenteredString(font, Math.round(shown * 100f) + "%", width / 2, groundY + 12, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------
    // 2) Portal: telas de espera
    // ------------------------------------------------------------------

    public static void startPortal() {
        PORTAL.start();
    }

    public static void stopPortal() {
        PORTAL.stop();
    }

    /** Fundo do portal em tela cheia, sem nenhum texto por cima. */
    public static void renderPortal(GuiGraphics graphics, int width, int height) {
        ResourceLocation frame = PORTAL.update();
        if (frame == null) {
            // Ainda sem quadros (ou arquivos não colocados no mod): fundo escuro
            graphics.fillGradient(0, 0, width, height, COLOR_BG_TOP, COLOR_BG_BOTTOM);
        } else {
            int texW = PORTAL.width();
            int texH = PORTAL.height();
            float scale = Math.max((float) width / texW, (float) height / texH);
            int drawW = Math.round(texW * scale);
            int drawH = Math.round(texH * scale);
            graphics.blit(frame, (width - drawW) / 2, (height - drawH) / 2, drawW, drawH,
                    0f, 0f, texW, texH, texW, texH);
        }
    }

    /** Linha de 2 pixels feita de quadradinhos (a corda). */
    private static void drawLine(GuiGraphics graphics, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        if (steps == 0) {
            return;
        }
        RenderSystem.enableBlend();
        for (int i = 0; i <= steps; i++) {
            int x = x1 + (x2 - x1) * i / steps;
            int y = y1 + (y2 - y1) * i / steps;
            graphics.fill(x, y, x + 2, y + 2, color);
        }
    }
}
