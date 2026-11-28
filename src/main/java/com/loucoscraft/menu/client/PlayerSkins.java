package com.loucoscraft.menu.client;

import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

/**
 * Skin usada nos bonecos dos menus: a da conta original do Minecraft com o mesmo nome de usuário
 * de quem abriu o jogo. A busca é feita uma vez só por abertura do jogo, em segundo plano.
 * Se a conta não existir ou a internet falhar, usa a skin padrão (Steve/Alex).
 */
public final class PlayerSkins {

    private static boolean requested = false;
    private static volatile ResourceLocation texture = null; // null = ainda carregando (mostra Steve enquanto isso)
    private static volatile boolean slim = false;            // true = braço fino (modelo Alex)

    private PlayerSkins() {
    }

    /** Pede a skin do usuário do jogo (só faz algo na primeira chamada). */
    public static void request() {
        if (requested) {
            return;
        }
        requested = true;

        String username = Minecraft.getInstance().getUser().getName();
        SkullBlockEntity.updateGameprofile(new GameProfile(null, username), profile -> {
            try {
                SkinManager skinManager = Minecraft.getInstance().getSkinManager();
                Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures =
                        skinManager.getInsecureSkinInformation(profile);
                MinecraftProfileTexture skin = textures.get(MinecraftProfileTexture.Type.SKIN);
                if (skin != null) {
                    texture = skinManager.registerTexture(skin, MinecraftProfileTexture.Type.SKIN);
                    slim = "slim".equals(skin.getMetadata("model"));
                    return;
                }
            } catch (Exception ignored) {
                // cai para a skin padrão abaixo
            }
            UUID uuid = UUIDUtil.getOrCreatePlayerUUID(profile);
            texture = DefaultPlayerSkin.getDefaultSkin(uuid);
            slim = "slim".equals(DefaultPlayerSkin.getSkinModelName(uuid));
        });
    }

    public static ResourceLocation texture() {
        ResourceLocation current = texture;
        return current != null ? current : DefaultPlayerSkin.getDefaultSkin();
    }

    public static boolean isSlim() {
        return slim;
    }
}
