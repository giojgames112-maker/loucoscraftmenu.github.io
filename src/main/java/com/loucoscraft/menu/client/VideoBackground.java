package com.loucoscraft.menu.client;

import net.minecraft.resources.ResourceLocation;

/**
 * Fundo animado da tela inicial (a partir do vídeo fundo-animado.mp4, sem áudio).
 *
 * Quadros em assets/loucoscraft_menu/textures/gui/bg/frame_0001.jpg, frame_0002.jpg, ...
 * O FPS abaixo precisa ser o mesmo usado ao gerar os quadros com o ffmpeg (fps=15).
 *
 * Toda a mecânica fica em FrameAnimation; esta classe só guarda as configurações desta animação.
 */
public final class VideoBackground {

    private static final FrameAnimation ANIMATION =
            new FrameAnimation("textures/gui/bg/frame_%04d.jpg", 15, false, "menu_video");

    private VideoBackground() {
    }

    /** Começa a carregar os quadros (pode ser chamado várias vezes). */
    public static void init() {
        ANIMATION.start();
    }

    public static void stop() {
        ANIMATION.stop();
    }

    /** Avança a animação e devolve a textura do quadro atual (null se não houver). */
    public static ResourceLocation update() {
        return ANIMATION.update();
    }

    public static boolean isReady() {
        return ANIMATION.isReady();
    }

    public static ResourceLocation location() {
        return ANIMATION.location();
    }

    public static int width() {
        return ANIMATION.width();
    }

    public static int height() {
        return ANIMATION.height();
    }
}
