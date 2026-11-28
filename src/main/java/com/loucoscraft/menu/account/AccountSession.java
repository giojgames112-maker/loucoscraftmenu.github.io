package com.loucoscraft.menu.account;

/**
 * Dados da conta do site que está logada neste jogo. Fica só na memória:
 * ao fechar o Minecraft, a pessoa precisa entrar de novo (por enquanto).
 * A senha nunca é guardada aqui.
 */
public final class AccountSession {

    private static volatile String accessToken = "";
    private static volatile String refreshToken = "";
    private static volatile String userId = "";
    private static volatile String email = "";

    // Dados do perfil (tabela perfis do site)
    private static volatile String username = "";
    private static volatile String minecraftNick = "";
    private static volatile boolean nickVerified = false;

    private AccountSession() {
    }

    public static boolean isLoggedIn() {
        return !accessToken.isEmpty();
    }

    static void setLogin(String access, String refresh, String id, String mail) {
        accessToken = access;
        refreshToken = refresh;
        userId = id;
        email = mail;
        username = "";
        minecraftNick = "";
        nickVerified = false;
    }

    static void setProfile(String name, String nick, boolean verified) {
        username = name;
        minecraftNick = nick;
        nickVerified = verified;
    }

    static void clear() {
        accessToken = "";
        refreshToken = "";
        userId = "";
        email = "";
        username = "";
        minecraftNick = "";
        nickVerified = false;
    }

    static String accessToken() {
        return accessToken;
    }

    static String userId() {
        return userId;
    }

    public static String email() {
        return email;
    }

    public static String minecraftNick() {
        return minecraftNick;
    }

    public static boolean isNickVerified() {
        return nickVerified;
    }

    /** Nome para mostrar na tela: o nome de usuário do site, ou o e-mail se o perfil não carregou. */
    public static String displayName() {
        if (!username.isEmpty()) {
            return username;
        }
        return email;
    }
}
