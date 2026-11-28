package com.loucoscraft.menu.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Tela de espera com o portal animado, sem texto (usada no lugar do "Entrando no mundo...").
 * Não faz nada além de mostrar: quem a fecha é o próprio jogo, ao avançar para a próxima etapa.
 */
public class LoucosPortalMessageScreen extends Screen {

    public LoucosPortalMessageScreen(Component message) {
        super(message);
    }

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

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
