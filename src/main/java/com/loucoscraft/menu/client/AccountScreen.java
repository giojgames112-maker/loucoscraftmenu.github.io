package com.loucoscraft.menu.client;

import com.loucoscraft.menu.account.AccountService;
import com.loucoscraft.menu.account.AccountSession;
import com.loucoscraft.menu.remote.RemoteConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * Tela da conta do site: entrar com e-mail e senha, ver as informações da conta e abrir o site.
 * O cadastro continua sendo feito no site.
 *
 * Todos os textos vêm dos arquivos de idioma (assets/loucoscraft_menu/lang/), então seguem
 * a língua escolhida no jogo. O botão "Abrir o site" só aparece se o endereço do site estiver
 * definido na configuração remota (tabela menu_config).
 */
public class AccountScreen extends Screen {

    private static final int PANEL_WIDTH = 280;
    private static final int FIELD_WIDTH = 200;
    private static final int FIELD_HEIGHT = 20;
    private static final int BUTTON_HEIGHT = 24;
    private static final int BUTTON_STEP = 30;
    private static final int ACCENT = 0xFFF2A93B;
    private static final int ACCENT_DANGER = 0xFFE5534B;

    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_MUTED = 0xFFB8B8B8;
    private static final int COLOR_ERROR = 0xFFFF6B6B;
    private static final int COLOR_OK = 0xFF7FE08A;

    private final Screen parent;

    private EditBox emailBox;
    private EditBox passwordBox;
    private StyledButton loginButton;

    // Guardados fora das caixas para não se perderem se a janela mudar de tamanho
    private String emailText = "";
    private String passwordText = "";

    private boolean busy = false;
    private Component status = null;
    private boolean statusIsError = false;
    private int panelTop;
    private String siteUrl = ""; // vazio = botão do site escondido

    public AccountScreen(Screen parent) {
        super(Component.translatable("loucoscraft_menu.account.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.panelTop = Math.max(24, this.height / 2 - 95);
        this.siteUrl = RemoteConfig.get().siteUrl();
        if (AccountSession.isLoggedIn()) {
            initLoggedIn();
        } else {
            initLoginForm();
        }
    }

    /** Espaço extra de layout quando o botão do site existe. */
    private int siteExtra() {
        return this.siteUrl.isEmpty() ? 0 : BUTTON_STEP;
    }

    private void addSiteButton(int x, int y) {
        if (this.siteUrl.isEmpty()) {
            return;
        }
        final String url = this.siteUrl;
        this.addRenderableWidget(new StyledButton(x, y, FIELD_WIDTH, BUTTON_HEIGHT,
                Component.translatable("loucoscraft_menu.account.open_site"), ACCENT,
                button -> Links.open(this, url)));
    }

    // ------------------------------------------------------------------
    // Formulário de login
    // ------------------------------------------------------------------
    private void initLoginForm() {
        int cx = this.width / 2;
        int fieldX = cx - FIELD_WIDTH / 2;

        this.emailBox = new EditBox(this.font, fieldX, panelTop + 42, FIELD_WIDTH, FIELD_HEIGHT,
                Component.translatable("loucoscraft_menu.account.email"));
        this.emailBox.setMaxLength(254);
        this.emailBox.setHint(Component.translatable("loucoscraft_menu.account.email"));
        this.emailBox.setValue(this.emailText);
        this.emailBox.setResponder(value -> this.emailText = value);
        this.addRenderableWidget(this.emailBox);

        this.passwordBox = new EditBox(this.font, fieldX, panelTop + 68, FIELD_WIDTH, FIELD_HEIGHT,
                Component.translatable("loucoscraft_menu.account.password"));
        this.passwordBox.setMaxLength(128);
        this.passwordBox.setHint(Component.translatable("loucoscraft_menu.account.password"));
        // Mostra bolinhas no lugar das letras
        this.passwordBox.setFormatter((text, offset) ->
                FormattedCharSequence.forward("\u2022".repeat(text.length()), Style.EMPTY));
        this.passwordBox.setValue(this.passwordText);
        this.passwordBox.setResponder(value -> this.passwordText = value);
        this.addRenderableWidget(this.passwordBox);

        int y = panelTop + 98;
        this.loginButton = new StyledButton(fieldX, y, FIELD_WIDTH, BUTTON_HEIGHT,
                Component.translatable("loucoscraft_menu.account.login"), ACCENT, button -> submit());
        this.loginButton.active = !this.busy;
        this.addRenderableWidget(this.loginButton);

        y += BUTTON_STEP;
        addSiteButton(fieldX, y);
        y += siteExtra();

        this.addRenderableWidget(new StyledButton(fieldX, y, FIELD_WIDTH, BUTTON_HEIGHT,
                Component.translatable("gui.back"), ACCENT, button -> this.onClose()));

        this.setInitialFocus(this.emailText.isEmpty() ? this.emailBox : this.passwordBox);
    }

    private void submit() {
        if (this.busy) {
            return;
        }
        String email = this.emailText.trim();
        if (email.isEmpty() || this.passwordText.isEmpty()) {
            setStatus(Component.translatable("loucoscraft_menu.account.error.fill_fields"), true);
            return;
        }

        this.busy = true;
        this.loginButton.active = false;
        setStatus(Component.translatable("loucoscraft_menu.account.logging_in"), false);

        // A resposta chega em outra thread; voltamos para a thread do jogo antes de mexer na tela.
        AccountService.login(email, this.passwordText)
                .thenAccept(result -> Minecraft.getInstance().execute(() -> onLoginResult(result)));
    }

    private void onLoginResult(AccountService.LoginResult result) {
        this.busy = false;
        boolean stillHere = this.minecraft != null && this.minecraft.screen == this;

        if (result.success()) {
            this.passwordText = ""; // a senha não fica na memória da tela
            if (stillHere) {
                // Se o perfil não carregou, o aviso aparece na tela da conta
                setStatus(result.errorKey() == null ? null : Component.translatable(result.errorKey()), true);
                this.rebuildWidgets();
            }
        } else if (stillHere) {
            setStatus(Component.translatable(result.errorKey()), true);
            this.loginButton.active = true;
        }
    }

    // ------------------------------------------------------------------
    // Conta logada
    // ------------------------------------------------------------------
    private void initLoggedIn() {
        int fieldX = this.width / 2 - FIELD_WIDTH / 2;

        int y = panelTop + 108;
        addSiteButton(fieldX, y);
        y += siteExtra();

        this.addRenderableWidget(new StyledButton(fieldX, y, FIELD_WIDTH, BUTTON_HEIGHT,
                Component.translatable("loucoscraft_menu.account.logout"), ACCENT_DANGER, button -> {
                    AccountService.logout();
                    this.emailText = "";
                    this.passwordText = "";
                    this.status = null;
                    this.rebuildWidgets();
                }));

        y += BUTTON_STEP;
        this.addRenderableWidget(new StyledButton(fieldX, y, FIELD_WIDTH, BUTTON_HEIGHT,
                Component.translatable("gui.back"), ACCENT, button -> this.onClose()));
    }

    // ------------------------------------------------------------------
    // Desenho
    // ------------------------------------------------------------------
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!MenuBackground.render(graphics, this.width, this.height, mouseX, mouseY, false)) {
            this.renderBackground(graphics);
        }
        graphics.fill(0, 0, this.width, this.height, 0x88000000);

        int cx = this.width / 2;
        int left = cx - PANEL_WIDTH / 2;
        int right = cx + PANEL_WIDTH / 2;
        int top = this.panelTop - 16;
        int bottom = this.panelTop + (AccountSession.isLoggedIn() ? 174 : 190) + siteExtra();
        drawPanel(graphics, left, top, right, bottom);

        graphics.drawCenteredString(this.font, this.title, cx, this.panelTop, COLOR_TEXT);

        if (AccountSession.isLoggedIn()) {
            renderAccountInfo(graphics, cx);
        } else {
            graphics.drawCenteredString(this.font,
                    Component.translatable("loucoscraft_menu.account.no_account_hint"), cx, this.panelTop + 22, COLOR_MUTED);
        }

        renderStatus(graphics, cx, AccountSession.isLoggedIn() ? this.panelTop + 88 : this.panelTop + 160 + siteExtra());

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderAccountInfo(GuiGraphics graphics, int cx) {
        int y = this.panelTop + 26;
        graphics.drawCenteredString(this.font,
                Component.translatable("loucoscraft_menu.account.signed_in_as", AccountSession.displayName()),
                cx, y, COLOR_TEXT);
        y += 14;
        graphics.drawCenteredString(this.font, Component.literal(AccountSession.email()), cx, y, COLOR_MUTED);
        y += 18;

        String nick = AccountSession.minecraftNick();
        if (nick.isEmpty()) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("loucoscraft_menu.account.nick_none"), cx, y, COLOR_MUTED);
        } else {
            graphics.drawCenteredString(this.font,
                    Component.translatable("loucoscraft_menu.account.minecraft_nick", nick), cx, y, COLOR_TEXT);
            y += 12;
            boolean verified = AccountSession.isNickVerified();
            graphics.drawCenteredString(this.font,
                    Component.translatable(verified
                            ? "loucoscraft_menu.account.verified"
                            : "loucoscraft_menu.account.not_verified"),
                    cx, y, verified ? COLOR_OK : COLOR_MUTED);
        }
        // Aqui entram depois os créditos, quando o site tiver essa informação.
    }

    /** Mensagem de status/erro, quebrada em linhas se for comprida. */
    private void renderStatus(GuiGraphics graphics, int cx, int y) {
        if (this.status == null) {
            return;
        }
        int color = this.statusIsError ? COLOR_ERROR : COLOR_MUTED;
        for (FormattedCharSequence line : this.font.split(FormattedText.of(this.status.getString()), PANEL_WIDTH - 20)) {
            graphics.drawCenteredString(this.font, line, cx, y, color);
            y += 11;
        }
    }

    private void setStatus(Component message, boolean error) {
        this.status = message;
        this.statusIsError = error;
    }

    private static void drawPanel(GuiGraphics graphics, int left, int top, int right, int bottom) {
        int background = 0xC0101018;
        int border = 0x55FFFFFF;
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, background);
        graphics.fill(left + 1, top, right - 1, top + 1, border);
        graphics.fill(left + 1, bottom - 1, right - 1, bottom, border);
        graphics.fill(left, top + 1, left + 1, bottom - 1, border);
        graphics.fill(right - 1, top + 1, right, bottom - 1, border);
    }

    // ------------------------------------------------------------------
    // Teclado e fechamento
    // ------------------------------------------------------------------
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean enter = keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER;
        if (enter && !AccountSession.isLoggedIn()) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        // Voltar à tela inicial (fechar com null abriria a tela inicial do zero)
        this.minecraft.setScreen(this.parent);
    }
}
