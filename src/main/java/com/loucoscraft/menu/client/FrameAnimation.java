package com.loucoscraft.menu.client;

import java.io.InputStream;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import com.loucoscraft.menu.LoucosCraftMenu;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Animação feita de uma sequência de quadros (JPG) guardados no mod, sem áudio.
 * Serve para qualquer pasta de quadros: cada animação é uma instância própria.
 *
 * Uma thread em segundo plano decodifica os quadros na frente, e a thread de desenho só troca a imagem
 * na hora certa. Assim o jogo não trava e só um quadro fica na memória da placa de vídeo.
 *
 * Os quadros devem se chamar frame_0001.jpg, frame_0002.jpg, ... (o padrão do caminho é configurável).
 * O FPS precisa ser o mesmo usado ao gerar os quadros com o ffmpeg.
 */
public final class FrameAnimation {

    private static final int PREFETCH = 8;        // quantos quadros ficam decodificados na frente
    private static final int MAX_FRAMES = 5000;   // limite de segurança na contagem de quadros

    private record Frame(int step, NativeImage image) {
    }

    private final String framePathFormat;  // ex.: "textures/gui/bg/frame_%04d.jpg"
    private final int fps;
    private final boolean pingPong;        // true = vai até o fim e volta (sem "corte" na emenda do loop)
    private final ResourceLocation textureLocation;

    private boolean probed = false;
    private int frameCount = 0;

    private DynamicTexture texture = null;
    private int width = 0;
    private int height = 0;

    private volatile boolean running = false;
    private volatile BlockingQueue<Frame> queue = null;
    private Thread worker = null;

    private int resumeStep = 0;   // de onde continuar quando a animação voltar a rodar
    private long nextFrameAt = 0; // quando trocar para o próximo quadro (nanossegundos)

    /**
     * @param framePathFormat caminho dentro de assets/loucoscraft_menu/, com %04d no lugar do número do quadro
     * @param fps             quadros por segundo
     * @param pingPong        se deve tocar para frente e para trás
     * @param textureName     nome interno da textura (único para cada animação)
     */
    public FrameAnimation(String framePathFormat, int fps, boolean pingPong, String textureName) {
        this.framePathFormat = framePathFormat;
        this.fps = fps;
        this.pingPong = pingPong;
        this.textureLocation = new ResourceLocation(LoucosCraftMenu.MODID, "dynamic/" + textureName);
    }

    /** Começa a carregar os quadros. Pode ser chamado várias vezes; só a primeira vale enquanto rodar. */
    public void start() {
        ResourceManager manager = Minecraft.getInstance().getResourceManager();

        if (!probed) {
            probed = true;
            int count = 0;
            while (count < MAX_FRAMES && manager.getResource(frameLocation(count + 1)).isPresent()) {
                count++;
            }
            frameCount = count;
            if (count > 0) {
                LoucosCraftMenu.LOGGER.info("Animação {}: {} quadros encontrados", framePathFormat, count);
            }
        }
        if (frameCount <= 0 || running) {
            return;
        }

        final int total = frameCount;
        final int period = periodFor(total);
        final int begin = resumeStep % period;
        final BlockingQueue<Frame> myQueue = new ArrayBlockingQueue<>(PREFETCH);
        queue = myQueue;
        running = true;
        nextFrameAt = 0;

        Thread thread = new Thread(() -> {
            int step = begin;
            try {
                while (running && queue == myQueue) {
                    Frame frame;
                    try (InputStream in = manager.open(frameLocation(frameIndexFor(step, total) + 1))) {
                        frame = new Frame(step, NativeImage.read(in));
                    }
                    boolean delivered = false;
                    while (running && queue == myQueue && !delivered) {
                        delivered = myQueue.offer(frame, 100, TimeUnit.MILLISECONDS);
                    }
                    if (!delivered || !running || queue != myQueue) {
                        // Parou enquanto isso: devolve a memória do quadro
                        if (!delivered) {
                            frame.image().close();
                        }
                        drain(myQueue);
                        return;
                    }
                    step = (step + 1) % period;
                }
            } catch (InterruptedException ignored) {
                // parada normal
            } catch (Exception e) {
                LoucosCraftMenu.LOGGER.warn("Falha ao carregar quadro da animação {}", framePathFormat, e);
            }
        }, "LoucosCraft-anim-" + textureLocation.getPath());
        thread.setDaemon(true);
        worker = thread;
        thread.start();
    }

    /** Para de carregar quadros e libera a memória dos que estavam na fila. */
    public void stop() {
        running = false;
        Thread thread = worker;
        worker = null;
        if (thread != null) {
            thread.interrupt();
        }
        BlockingQueue<Frame> old = queue;
        queue = null;
        drain(old);
    }

    /**
     * Chamar a cada frame de desenho. Avança a animação quando chega a hora do próximo quadro e devolve
     * a textura do quadro atual, ou null se ainda não há nenhum (sem quadros no mod, ou ainda carregando).
     */
    public ResourceLocation update() {
        advance();
        return texture != null ? textureLocation : null;
    }

    private void advance() {
        BlockingQueue<Frame> q = queue;
        if (!running || q == null) {
            return;
        }
        long now = System.nanoTime();
        if (texture != null && now < nextFrameAt) {
            return;
        }
        Frame frame = q.poll();
        if (frame == null) {
            return; // o decodificador ainda não terminou o próximo; continua mostrando o atual
        }
        upload(frame.image());
        resumeStep = frame.step() + 1;

        long interval = 1_000_000_000L / fps;
        if (nextFrameAt == 0 || now - nextFrameAt > 250_000_000L) {
            nextFrameAt = now + interval;
        } else {
            nextFrameAt += interval;
        }
    }

    /** Só a thread de desenho chama isto. */
    private void upload(NativeImage image) {
        if (texture == null) {
            width = image.getWidth();
            height = image.getHeight();
            texture = new DynamicTexture(image); // a textura passa a ser dona da imagem
            Minecraft.getInstance().getTextureManager().register(textureLocation, texture);
            return;
        }
        NativeImage target = texture.getPixels();
        if (target != null && target.getWidth() == image.getWidth() && target.getHeight() == image.getHeight()) {
            target.copyFrom(image);
            texture.upload();
        }
        image.close();
    }

    private static void drain(BlockingQueue<Frame> q) {
        if (q == null) {
            return;
        }
        Frame frame;
        while ((frame = q.poll()) != null) {
            frame.image().close();
        }
    }

    // ----- Ordem de reprodução -----

    /** Quantos "passos" tem um ciclo completo. No vai-e-volta, o primeiro e o último quadro não repetem. */
    private int periodFor(int total) {
        return (pingPong && total > 1) ? 2 * total - 2 : total;
    }

    /** Qual quadro (começando em 0) mostrar em cada passo do ciclo. */
    private int frameIndexFor(int step, int total) {
        if (!pingPong || total <= 1 || step < total) {
            return step;
        }
        return 2 * (total - 1) - step;
    }

    private ResourceLocation frameLocation(int number) {
        return new ResourceLocation(LoucosCraftMenu.MODID, String.format(framePathFormat, number));
    }

    /** True quando já existe pelo menos um quadro na tela para desenhar. */
    public boolean isReady() {
        return texture != null;
    }

    public ResourceLocation location() {
        return textureLocation;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }
}
