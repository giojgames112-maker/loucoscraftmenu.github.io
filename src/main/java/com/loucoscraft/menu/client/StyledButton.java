package com.loucoscraft.menu.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Botão com visual próprio, desenhado só por código (sem imagens):
 * fundo escuro translúcido, cantos levemente arredondados e uma cor de destaque no contorno ao passar o mouse.
 */
public class StyledButton extends Button {

    private static final int BG_NORMAL = 0xB0101018;
    private static final int BORDER_NORMAL = 0x55FFFFFF;
    private static final int TEXT_NORMAL = 0xFFE6E6E6;
    private static final int TEXT_HOVER = 0xFFFFFFFF;

    private final int accent; // 0xAARRGGBB

    public StyledButton(int x, int y, int width, int height, Component label, int accent, OnPress onPress) {
        super(x, y, width, height, label, onPress, DEFAULT_NARRATION);
        this.accent = accent;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.getX();
        int y = this.getY();
        int w = this.getWidth();
        int h = this.getHeight();
        boolean hovered = this.isHoveredOrFocused();

        int border = hovered ? this.accent : BORDER_NORMAL;

        // Fundo (sem tocar nas bordas, para nada ser desenhado duas vezes)
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, BG_NORMAL);
        if (hovered) {
            // Camada de cor de destaque por cima do fundo escuro
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, withAlpha(this.accent, 0x40));
        }

        // Contorno de 1 pixel
        graphics.fill(x + 1, y, x + w - 1, y + 1, border);
        graphics.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        graphics.fill(x, y + 1, x + 1, y + h - 1, border);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, border);

        // Texto centralizado
        int textColor = this.active ? (hovered ? TEXT_HOVER : TEXT_NORMAL) : 0xFF808080;
        graphics.drawCenteredString(Minecraft.getInstance().font, this.getMessage(),
                x + w / 2, y + (h - 8) / 2, textColor);
    }

    /** Troca só a transparência de uma cor 0xAARRGGBB. */
    private static int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }
}
