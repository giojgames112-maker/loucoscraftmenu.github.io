package com.loucoscraft.menu.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;

/**
 * Tela "Carregando terreno..." (entrar num servidor, trocar de dimensão/mundo): só o portal animado, sem texto.
 *
 * Herda da tela original só para manter o comportamento dela: é a original que decide quando
 * fechar (quando o terreno chega), e o jogo procura por ela pelo tipo. Aqui só trocamos o desenho.
 */
public class LoucosReceivingLevelScreen extends ReceivingLevelScreen {

    @Override
    protected void init() {
        LoadingRenderer.startPortal();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        LoadingRenderer.renderPortal(graphics, this.width, this.height);
    }

    @Override
    public void removed() {
        LoadingRenderer.stopPortal();
    }
}
