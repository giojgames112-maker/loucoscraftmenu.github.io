package com.loucoscraft.menu.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * Abre links no navegador. Sempre passa pela tela de confirmação do próprio Minecraft, que mostra o
 * endereço completo antes de abrir: assim, mesmo um link vindo da configuração remota nunca abre sozinho.
 */
public final class Links {

    private Links() {
    }

    /** @param returnTo tela para onde voltar depois da confirmação (aceitando ou não) */
    public static void open(Screen returnTo, String url) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new ConfirmLinkScreen(accepted -> {
            if (accepted) {
                Util.getPlatform().openUri(url);
            }
            minecraft.setScreen(returnTo);
        }, url, true));
    }
}
