package com.loucoscraft.menu.client;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import com.loucoscraft.menu.LoucosCraftMenu;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Ajuda a achar as imagens do mod (pasta assets/loucoscraft_menu/textures/gui/)
 * e descobrir o tamanho delas em pixels.
 */
public final class GuiImages {

    private static final Map<ResourceLocation, int[]> SIZES = new HashMap<>();

    private GuiImages() {
    }

    /** Endereço de uma imagem da pasta textures/gui, pelo nome sem extensão. Ex.: tex("fundo"). */
    public static ResourceLocation tex(String name) {
        return new ResourceLocation(LoucosCraftMenu.MODID, "textures/gui/" + name + ".png");
    }

    /** Devolve {largura, altura} da imagem, ou null se o arquivo não existir. O resultado fica guardado. */
    public static int[] size(ResourceLocation location) {
        if (SIZES.containsKey(location)) {
            return SIZES.get(location);
        }
        int[] result = null;
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        if (manager.getResource(location).isPresent()) {
            try (InputStream in = manager.open(location); NativeImage image = NativeImage.read(in)) {
                result = new int[] { image.getWidth(), image.getHeight() };
            } catch (Exception e) {
                LoucosCraftMenu.LOGGER.warn("Não foi possível ler a imagem {}", location, e);
            }
        }
        SIZES.put(location, result);
        return result;
    }
}
