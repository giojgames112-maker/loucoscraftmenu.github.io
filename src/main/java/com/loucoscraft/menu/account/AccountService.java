package com.loucoscraft.menu.account;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.loucoscraft.menu.LoucosCraftMenu;

/**
 * Conversa com o Supabase do site: entrar com e-mail/senha e ler o perfil.
 * Tudo roda em segundo plano (nunca na thread do jogo) e devolve o resultado por CompletableFuture.
 *
 * Segurança: a senha e os tokens nunca vão para o log.
 */
public final class AccountService {

    private static final String KEY_PREFIX = "loucoscraft_menu.account.error.";
    public static final String ERROR_INVALID_CREDENTIALS = KEY_PREFIX + "invalid_credentials";
    public static final String ERROR_EMAIL_NOT_CONFIRMED = KEY_PREFIX + "email_not_confirmed";
    public static final String ERROR_RATE_LIMIT = KEY_PREFIX + "rate_limit";
    public static final String ERROR_NETWORK = KEY_PREFIX + "network";
    public static final String ERROR_GENERIC = KEY_PREFIX + "generic";
    public static final String ERROR_PROFILE = KEY_PREFIX + "profile";

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "LoucosCraft-account");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * Resultado do login. Se success for true e errorKey não for null, a pessoa entrou
     * mas o perfil não carregou (errorKey é a chave de tradução do aviso).
     */
    public record LoginResult(boolean success, String errorKey) {
    }

    private record Response(int status, String body) {
    }

    private AccountService() {
    }

    /** Entra com e-mail e senha da conta do site. */
    public static CompletableFuture<LoginResult> login(String email, String password) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("email", email);
                body.addProperty("password", password);

                Response response = request("POST", "/auth/v1/token?grant_type=password", Map.of(), body.toString());
                if (response.status() != 200) {
                    return new LoginResult(false, errorKeyFor(response));
                }

                JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                JsonObject user = json.has("user") && json.get("user").isJsonObject() ? json.getAsJsonObject("user") : null;
                String accessToken = string(json, "access_token");
                String userId = string(user, "id");
                if (accessToken.isEmpty() || userId.isEmpty()) {
                    return new LoginResult(false, ERROR_GENERIC);
                }
                AccountSession.setLogin(accessToken, string(json, "refresh_token"), userId, string(user, "email"));

                boolean profileLoaded = loadProfile();
                return new LoginResult(true, profileLoaded ? null : ERROR_PROFILE);
            } catch (Exception e) {
                // Só o tipo do erro vai para o log: a mensagem poderia conter dados da requisição
                LoucosCraftMenu.LOGGER.warn("Falha ao entrar na conta ({})", e.getClass().getSimpleName());
                return new LoginResult(false, ERROR_NETWORK);
            }
        }, EXECUTOR);
    }

    /** Sai da conta: limpa a sessão local e avisa o servidor (sem esperar resposta). */
    public static void logout() {
        final String token = AccountSession.accessToken();
        AccountSession.clear();
        if (token.isEmpty()) {
            return;
        }
        EXECUTOR.execute(() -> {
            try {
                request("POST", "/auth/v1/logout", Map.of("Authorization", "Bearer " + token), null);
            } catch (Exception ignored) {
                // melhor esforço: a sessão local já foi apagada
            }
        });
    }

    /** Lê o perfil da pessoa logada (o banco só devolve a linha dela, por causa do RLS). */
    private static boolean loadProfile() {
        try {
            String id = URLEncoder.encode(AccountSession.userId(), StandardCharsets.UTF_8);
            Response response = request("GET",
                    "/rest/v1/perfis?select=username,nick_minecraft,vinculo_verificado&id=eq." + id,
                    Map.of("Authorization", "Bearer " + AccountSession.accessToken()), null);
            if (response.status() != 200) {
                return false;
            }
            JsonArray rows = JsonParser.parseString(response.body()).getAsJsonArray();
            if (rows.isEmpty()) {
                AccountSession.setProfile("", "", false);
                return true;
            }
            JsonObject row = rows.get(0).getAsJsonObject();
            JsonElement verified = row.get("vinculo_verificado");
            AccountSession.setProfile(
                    string(row, "username"),
                    string(row, "nick_minecraft"),
                    verified != null && !verified.isJsonNull() && verified.getAsBoolean());
            return true;
        } catch (Exception e) {
            LoucosCraftMenu.LOGGER.warn("Falha ao carregar o perfil ({})", e.getClass().getSimpleName());
            return false;
        }
    }

    /** Escolhe a mensagem certa (chave de tradução) conforme a resposta de erro do Supabase. */
    private static String errorKeyFor(Response response) {
        if (response.status() == 429) {
            return ERROR_RATE_LIMIT;
        }
        String code = "";
        String text = "";
        try {
            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            code = string(json, "error_code");
            text = (string(json, "msg") + " " + string(json, "error_description")).toLowerCase();
        } catch (Exception ignored) {
            // corpo que não é JSON: cai na mensagem genérica
        }
        if (code.equals("email_not_confirmed") || text.contains("email not confirmed")) {
            return ERROR_EMAIL_NOT_CONFIRMED;
        }
        if (code.equals("invalid_credentials") || text.contains("invalid login credentials")) {
            return ERROR_INVALID_CREDENTIALS;
        }
        return ERROR_GENERIC;
    }

    private static Response request(String method, String path, Map<String, String> headers, String body)
            throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(AccountConfig.SUPABASE_URL + path).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(15_000);
            connection.setRequestProperty("apikey", AccountConfig.SUPABASE_ANON_KEY);
            connection.setRequestProperty("Accept", "application/json");
            headers.forEach(connection::setRequestProperty);

            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }

            int status = connection.getResponseCode();
            InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String text = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return new Response(status, text);
        } finally {
            connection.disconnect();
        }
    }

    private static String string(JsonObject object, String key) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) {
            return "";
        }
        return object.get(key).getAsString();
    }
}
