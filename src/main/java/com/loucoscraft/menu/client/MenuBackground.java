package com.loucoscraft.menu.client;

import com.loucoscraft.menu.remote.RemoteConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Desenha o fundo do menu. Ordem de preferência:
 * 1) fundo remoto (imagem escolhida pelo painel, quando "usar_fundo_remoto" está ligado);
 * 2) quadro atual do fundo animado (vídeo do mod);
 * 3) imagem fundo.png de reserva.
 * Usado pela tela inicial e pelas telas que abrem a partir dela, para todas terem o mesmo visual.
 */
public final class MenuBackground {

    private static final ResourceLocation FALLBACK = GuiImages.tex("fundo");
    private static final float PARALLAX = 0.03f; // intensidade do movimento com o mouse (só em imagens paradas)

    private MenuBackground() {
    }

    /**
     * @param animate true avança o vídeo de fundo (use na tela que toca a animação);
     *                false só mostra o último quadro (telas secundárias)
     * @return false se não há imagem nenhuma para desenhar (o chamador usa o fundo padrão do jogo)
     */
    public static boolean render(GuiGraphics graphics, int screenWidth, int screenHeight,
                                 int mouseX, int mouseY, boolean animate) {
        ResourceLocation texture;
        int[] size;
        float parallax;

        ResourceLocation remote = RemoteConfig.get().usarFundoRemoto() ? RemoteBackground.current() : null;
        if (remote != null) {
            texture = remote;
            size = new int[] { RemoteBackground.width(), RemoteBackground.height() };
            parallax = PARALLAX;
        } else {
            ResourceLocation video = animate ? VideoBackground.update()
                    : (VideoBackground.isReady() ? VideoBackground.location() : null);
            if (video != null) {
                texture = video;
                size = new int[] { VideoBackground.width(), VideoBackground.height() };
                parallax = 0f;
            } else {
                texture = FALLBACK;
                size = GuiImages.size(FALLBACK);
                parallax = PARALLAX;
            }
        }
        if (size == null) {
            return false;
        }

        // Escala "cobrir" + uma folga extra nas bordas para o parallax não mostrar vazio
        float scale = Math.max((float) screenWidth / size[0], (float) screenHeight / size[1]) * (1f + parallax * 2f);
        int drawWidth = Math.round(size[0] * scale);
        int drawHeight = Math.round(size[1] * scale);
        float shiftX = (0.5f - (float) mouseX / screenWidth) * parallax * 1.8f * drawWidth;
        float shiftY = (0.5f - (float) mouseY / screenHeight) * parallax * 1.8f * drawHeight;
        int drawX = Math.round((screenWidth - drawWidth) / 2f + shiftX);
        int drawY = Math.round((screenHeight - drawHeight) / 2f + shiftY);
        graphics.blit(texture, drawX, drawY, drawWidth, drawHeight,
                0f, 0f, size[0], size[1], size[0], size[1]);
        return true;
    }
}
