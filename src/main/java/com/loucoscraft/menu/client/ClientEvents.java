package com.loucoscraft.menu.client;

import com.loucoscraft.menu.LoucosCraftMenu;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Eventos que só existem no cliente (jogo do jogador, não no servidor).
 * Aqui trocamos telas do Minecraft pelas nossas.
 */
@Mod.EventBusSubscriber(modid = LoucosCraftMenu.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientEvents {

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        var screen = event.getNewScreen();

        // Tela inicial
        if (screen instanceof TitleScreen) {
            event.setNewScreen(new LoucosTitleScreen());
            return;
        }

        // Geração do mundo (porcentagem ao criar/abrir um mundo): boneco puxando a barra
        if (screen instanceof LevelLoadingScreen vanilla) {
            LoucosLevelLoadingScreen custom = LoucosLevelLoadingScreen.from(vanilla);
            if (custom != null) {
                event.setNewScreen(custom);
            }
            return;
        }

        // "Carregando terreno..." (entrar no servidor, trocar de dimensão): portal.
        // A nossa herda da original, então precisamos evitar trocar a nossa de novo.
        if (screen instanceof ReceivingLevelScreen && !(screen instanceof LoucosReceivingLevelScreen)) {
            event.setNewScreen(new LoucosReceivingLevelScreen());
            return;
        }

        // "Entrando no mundo..." : portal. Essa tela genérica também é usada para outras mensagens
        // (como "Salvando o mundo"), então só trocamos quando for a mensagem de entrar no mundo.
        if (screen instanceof GenericDirtMessageScreen
                && screen.getTitle().getContents() instanceof TranslatableContents contents
                && "connect.joining".equals(contents.getKey())) {
            event.setNewScreen(new LoucosPortalMessageScreen(screen.getTitle()));
        }
    }
}
