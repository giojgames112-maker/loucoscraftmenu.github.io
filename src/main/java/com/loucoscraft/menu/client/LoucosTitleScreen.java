package com.loucoscraft.menu.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.client.gui.ModListScreen;

import com.loucoscraft.menu.LoucosCraftMenu;
import com.loucoscraft.menu.account.AccountSession;
import com.loucoscraft.menu.remote.RemoteConfig;

/**
 * Nossa tela inicial: fundo animado, título, botões e o boneco andando na parte de baixo.
 *
 * Imagens em: src/main/resources/assets/loucoscraft_menu/textures/gui/
 * Se alguma imagem faltar, o elemento correspondente usa o visual padrão do jogo.
 */
public class LoucosTitleScreen extends Screen {

    // ----- Links -----
    private static final String DISCORD_URL = "https://discord.gg/UU8RhXbSKG";

    // ----- Imagens (nomes dos arquivos .png em textures/gui, sem a extensão) -----
    private static final ResourceLocation TITLE_IMAGE = GuiImages.tex("loucos_craft_titulo");

    // ----- Layout -----
    private static final int TITLE_WIDTH = 309;
    private static final int TITLE_HEIGHT = 100;
    private static final int TITLE_TOP = 2;
    private static final int MENU_BUTTON_WIDTH = 180;
    private static final int MENU_BUTTON_HEIGHT = 24;
    private static final int MENU_BUTTON_GAP = 6;
    private static final int FOOTER_BUTTON_WIDTH = 110;
    private static final int FOOTER_MARGIN = 10;
    private static final int ACCOUNT_BUTTON_WIDTH = 120;

    // ----- Cores de destaque dos botões (formato 0xAARRGGBB) -----
    private static final int ACCENT_DEFAULT = 0xFFF2A93B; // âmbar
    private static final int ACCENT_DISCORD = 0xFF5865F2;
    private static final int ACCENT_QUIT = 0xFFE5534B;

    // ----- Configurações do boneco (mexa aqui para ajustar) -----
    private static final float WALKER_SCALE = 32f;        // tamanho do boneco
    private static final float WALKER_SPEED = 45f;        // pixels por segundo
    private static final float WALKER_MARGIN = 50f;       // distância das bordas da janela
    private static final float WALKER_FEET_OFFSET = 6f;   // distância dos pés até o fundo da janela
    private static final float WALKER_LIMB_SPEED = 7f;    // velocidade do balançar de braços/pernas (maior = mais rápido)

    // ----- Música (arquivo opcional: assets/loucoscraft_menu/sounds/menu_music.ogg) -----
    private static final ResourceLocation MUSIC_FILE =
            new ResourceLocation(LoucosCraftMenu.MODID, "sounds/menu_music.ogg");
    // Evento de som definido em sounds.json ("menu_music"). Não precisa registrar: o mod continua só de cliente.
    private static final SoundEvent MENU_MUSIC =
            SoundEvent.createVariableRangeEvent(new ResourceLocation(LoucosCraftMenu.MODID, "menu_music"));
    private static final int MUSIC_MIN_DELAY = 20;  // pausa entre repetições, em ticks (20 = 1 segundo)
    private static final int MUSIC_MAX_DELAY = 100;
    private static boolean musicChecked = false;
    private static boolean hasMusic = false;

    private final long startTime = System.currentTimeMillis();
    private int pollTicks = 0; // conta os ticks (20 por segundo) até a próxima checagem da configuração remota

    public LoucosTitleScreen() {
        super(Component.literal("Loucos_Craft"));
    }

    @Override
    protected void init() {
        PlayerSkins.request();
        checkMusic();
        VideoBackground.init();
        RemoteConfig.refreshAsync(); // configuração pela internet (aviso, links, fundo); usa a última salva se estiver offline

        int w = this.width;
        int h = this.height;

        // Coluna central logo abaixo do título. Os textos usam as traduções do próprio jogo,
        // então seguem o idioma escolhido nas opções.
        int x = w / 2 - MENU_BUTTON_WIDTH / 2;
        int y = TITLE_TOP + TITLE_HEIGHT + 12;
        int step = MENU_BUTTON_HEIGHT + MENU_BUTTON_GAP;

        this.addRenderableWidget(new StyledButton(x, y, MENU_BUTTON_WIDTH, MENU_BUTTON_HEIGHT,
                Component.translatable("menu.singleplayer"), ACCENT_DEFAULT,
                button -> this.minecraft.setScreen(new SelectWorldScreen(this))));

        this.addRenderableWidget(new StyledButton(x, y + step, MENU_BUTTON_WIDTH, MENU_BUTTON_HEIGHT,
                Component.translatable("menu.multiplayer"), ACCENT_DEFAULT,
                button -> this.minecraft.setScreen(new JoinMultiplayerScreen(this))));

        this.addRenderableWidget(new StyledButton(x, y + step * 2, MENU_BUTTON_WIDTH, MENU_BUTTON_HEIGHT,
                Component.translatable("fml.menu.mods"), ACCENT_DEFAULT,
                button -> this.minecraft.setScreen(new ModListScreen(this))));

        this.addRenderableWidget(new StyledButton(x, y + step * 3, MENU_BUTTON_WIDTH, MENU_BUTTON_HEIGHT,
                Component.translatable("menu.options"), ACCENT_DEFAULT,
                button -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options))));

        // Rodapé: Discord (esquerda) e Sair (direita)
        int footerY = h - MENU_BUTTON_HEIGHT - FOOTER_MARGIN;
        this.addRenderableWidget(new StyledButton(FOOTER_MARGIN, footerY, FOOTER_BUTTON_WIDTH, MENU_BUTTON_HEIGHT,
                Component.literal("Discord"), ACCENT_DISCORD,
                button -> Links.open(this, discordLink())));

        this.addRenderableWidget(new StyledButton(w - FOOTER_BUTTON_WIDTH - FOOTER_MARGIN, footerY,
                FOOTER_BUTTON_WIDTH, MENU_BUTTON_HEIGHT,
                Component.translatable("menu.quit"), ACCENT_QUIT,
                button -> this.minecraft.stop()));

        // Conta do site: canto superior direito. Mostra "Entrar" ou o nome da conta logada.
        Component accountLabel = AccountSession.isLoggedIn()
                ? Component.literal(this.font.plainSubstrByWidth(AccountSession.displayName(), ACCOUNT_BUTTON_WIDTH - 12))
                : Component.translatable("loucoscraft_menu.account.sign_in");
        this.addRenderableWidget(new StyledButton(w - ACCOUNT_BUTTON_WIDTH - FOOTER_MARGIN, FOOTER_MARGIN,
                ACCOUNT_BUTTON_WIDTH, MENU_BUTTON_HEIGHT, accountLabel, ACCENT_DEFAULT,
                button -> this.minecraft.setScreen(new AccountScreen(this))));
    }

    /** Confere uma vez se o arquivo de música existe. */
    private void checkMusic() {
        if (!musicChecked) {
            musicChecked = true;
            hasMusic = this.minecraft.getResourceManager().getResource(MUSIC_FILE).isPresent();
        }
    }

    /**
     * Música da tela inicial. O jogo chama isto sozinho e toca o que devolvermos,
     * no volume do controle "Música" das opções. Sem o arquivo .ogg, toca a música padrão do menu.
     */
    @Override
    public Music getBackgroundMusic() {
        if (!hasMusic) {
            return null;
        }
        return new Music(Holder.direct(MENU_MUSIC), MUSIC_MIN_DELAY, MUSIC_MAX_DELAY, true);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderCustomBackground(graphics, mouseX, mouseY);
        this.renderWalker(graphics);
        this.renderTitle(graphics);
        this.renderNotice(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** Link do Discord: o da configuração remota, se houver; senão, o que vem dentro do mod. */
    private static String discordLink() {
        String remote = RemoteConfig.get().discordUrl();
        return remote.isEmpty() ? DISCORD_URL : remote;
    }

    /** Aviso do dia (vem da configuração remota, no idioma do jogo), numa faixa logo abaixo dos botões. */
    private void renderNotice(GuiGraphics graphics) {
        boolean portuguese = this.minecraft.options.languageCode.startsWith("pt");
        String notice = RemoteConfig.get().aviso(portuguese);
        if (notice.isEmpty()) {
            return;
        }
        int boxWidth = Math.min(this.width - 40, this.font.width(notice) + 24);
        int belowButtons = TITLE_TOP + TITLE_HEIGHT + 12 + (MENU_BUTTON_HEIGHT + MENU_BUTTON_GAP) * 4 + 4;
        int y = Math.min(belowButtons, this.height - MENU_BUTTON_HEIGHT - FOOTER_MARGIN - 26);
        int x = (this.width - boxWidth) / 2;
        graphics.fill(x, y, x + boxWidth, y + 17, 0xB0101018);
        graphics.fill(x, y, x + boxWidth, y + 1, ACCENT_DEFAULT);
        graphics.drawCenteredString(this.font, this.font.plainSubstrByWidth(notice, boxWidth - 12),
                this.width / 2, y + 5, 0xFFFFFFFF);
    }

    /** Fundo: quadro atual do vídeo (ou fundo.png). Sem imagem nenhuma, usa o fundo padrão do jogo. */
    private void renderCustomBackground(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!MenuBackground.render(graphics, this.width, this.height, mouseX, mouseY, true)) {
            this.renderBackground(graphics);
        }
    }

    /** Título: imagem no topo, centralizada. Sem imagem, escreve o nome. */
    private void renderTitle(GuiGraphics graphics) {
        int[] size = GuiImages.size(TITLE_IMAGE);
        if (size == null) {
            graphics.drawCenteredString(this.font, this.title, this.width / 2, TITLE_TOP + 40, 0xFFFFFF);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(TITLE_IMAGE, this.width / 2 - 155, TITLE_TOP, TITLE_WIDTH, TITLE_HEIGHT,
                0f, 0f, size[0], size[1], size[0], size[1]);
    }

    /** Desenha o boneco andando de um lado para o outro na parte de baixo da janela. */
    private void renderWalker(GuiGraphics graphics) {
        float time = (System.currentTimeMillis() - this.startTime) / 1000f;

        // Posição: vai da esquerda para a direita e volta
        float range = Math.max(1f, this.width - WALKER_MARGIN * 2);
        float cycle = (range * 2f) / WALKER_SPEED;
        float t = time % cycle;
        boolean goingRight = t < cycle / 2f;
        float offset = goingRight ? t * WALKER_SPEED : range * 2f - t * WALKER_SPEED;
        float x = WALKER_MARGIN + offset;
        float y = this.height - WALKER_FEET_OFFSET;

        // Direção do olhar: de lado, conforme o sentido da caminhada.
        // Se ele andar "de costas", troque o sinal (-90 <-> 90).
        float yaw = goingRight ? -90f : 90f;

        WalkerRenderer.render(graphics, x, y, WALKER_SCALE, yaw, time * WALKER_LIMB_SPEED, false);
    }

    @Override
    public void tick() {
        // Com o menu aberto, confere a configuração remota a cada 10 segundos (200 ticks). Assim, o que for
        // alterado no painel aparece sem precisar fechar e abrir o jogo.
        if (++this.pollTicks >= 200) {
            this.pollTicks = 0;
            RemoteConfig.refreshAsync();
        }
    }

    @Override
    public void removed() {
        // Ao sair da tela inicial, para de decodificar o fundo animado
        VideoBackground.stop();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        // Na tela inicial o ESC não deve fechar a tela.
        return false;
    }
}
