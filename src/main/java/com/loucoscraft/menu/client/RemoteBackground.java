package com.loucoscraft.menu.client;

import java.io.ByteArrayInputStream;

import com.loucoscraft.menu.LoucosCraftMenu;
import com.loucoscraft.menu.remote.RemoteAssets;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Transforma a imagem de fundo baixada (RemoteAssets) em textura do jogo.
 * Só a thread de desenho deve chamar current().
 */
public final class RemoteBackground {

    private static final ResourceLocation LOCATION =
            new ResourceLocation(LoucosCraftMenu.MODID, "dynamic/remote_background");
    private static final int MAX_SIDE = 4096; // lado máximo aceito, em pixels

    private static DynamicTexture texture = null;
    private static int width = 0;
    private static int height = 0;

    private RemoteBackground() {
    }

    /** Textura do fundo remoto, ou null se ainda não há (não configurado, baixando, ou imagem inválida). */
    public static ResourceLocation current() {
        byte[] bytes = RemoteAssets.takeBackground();
        if (bytes != null) {
            load(bytes);
        }
        return texture != null ? LOCATION : null;
    }

    public static int width() {
        return width;
    }

    public static int height() {
        return height;
    }

    private static void load(byte[] bytes) {
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
            if (image.getWidth() > MAX_SIDE || image.getHeight() > MAX_SIDE) {
                LoucosCraftMenu.LOGGER.warn("Fundo remoto ignorado: tamanho {}x{} grande demais",
                        image.getWidth(), image.getHeight());
                image.close();
                return;
            }
            if (texture != null) {
                Minecraft.getInstance().getTextureManager().release(LOCATION); // libera a anterior
                texture = null;
            }
            width = image.getWidth();
            height = image.getHeight();
            texture = new DynamicTexture(image); // a textura passa a ser dona da imagem
            Minecraft.getInstance().getTextureManager().register(LOCATION, texture);
        } catch (Exception e) {
            LoucosCraftMenu.LOGGER.warn("Fundo remoto inválido ({})", e.getClass().getSimpleName());
        }
    }
}
