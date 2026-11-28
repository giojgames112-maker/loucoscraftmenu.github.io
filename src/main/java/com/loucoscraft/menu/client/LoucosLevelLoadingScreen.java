package com.loucoscraft.menu.client;

import java.lang.reflect.Field;

import com.loucoscraft.menu.LoucosCraftMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.util.Mth;

/**
 * Tela de geração/carregamento do mundo (a que mostra a porcentagem ao criar ou abrir um mundo),
 * no lugar da original: só o boneco puxando a barra de progresso (sem portal).
 */
public class LoucosLevelLoadingScreen extends Screen {

    private final StoringChunkProgressListener progressListener;
    private float shownProgress = 0f; // o que está sendo mostrado (acompanha o real de forma suave)

    private LoucosLevelLoadingScreen(StoringChunkProgressListener progressListener) {
        super(Component.translatable("loucoscraft_menu.loading.generating"));
        this.progressListener = progressListener;
    }

    /**
     * Cria a nossa tela a partir da original. Devolve null se não for possível ler o progresso
     * (nesse caso o jogo continua com a tela original, sem erro).
     */
    public static LoucosLevelLoadingScreen from(LevelLoadingScreen vanilla) {
        // O campo do progresso é privado na tela original. Procuramos pelo TIPO do campo (e não pelo nome),
        // porque os nomes internos mudam entre o ambiente de teste e o jogo normal.
        for (Field field : LevelLoadingScreen.class.getDeclaredFields()) {
            if (StoringChunkProgressListener.class.isAssignableFrom(field.getType())) {
                try {
                    field.setAccessible(true);
                    Object value = field.get(vanilla);
                    if (value instanceof StoringChunkProgressListener listener) {
                        return new LoucosLevelLoadingScreen(listener);
                    }
                } catch (Exception e) {
                    LoucosCraftMenu.LOGGER.warn("Não foi possível ler o progresso do mundo ({})",
                            e.getClass().getSimpleName());
                }
            }
        }
        return null;
    }

    @Override
    protected void init() {
        PlayerSkins.request();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float target = Mth.clamp(this.progressListener.getProgress(), 0, 100) / 100f;
        if (target >= 1f) {
            this.shownProgress = 1f;
        } else {
            // Anda um pedaço do caminho até o valor real a cada quadro (movimento suave, sem pulos)
            this.shownProgress += (target - this.shownProgress) * 0.12f;
        }
        LoadingRenderer.renderProgress(graphics, this.width, this.height, this.shownProgress, this.title);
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
