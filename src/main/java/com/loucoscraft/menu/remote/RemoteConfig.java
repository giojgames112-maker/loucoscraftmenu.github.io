package com.loucoscraft.menu.remote;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.loucoscraft.menu.LoucosCraftMenu;
import net.minecraft.client.Minecraft;

/**
 * Configuração do menu vinda da internet (tabela menu_config do Supabase, leitura pública).
 *
 * - É pedida em segundo plano ao abrir o menu e, com o menu aberto, de tempos em tempos (a tela inicial
 *   chama refreshAsync()). Nunca mais de uma vez a cada 10 segundos, para não sobrecarregar o servidor.
 * - A última resposta boa fica salva no disco: sem internet, o mod usa o que já tinha.
 * - Tudo o que chega é conferido antes de ser usado (tamanho, formato e, para arquivos, o endereço).
 * - Se algo falhar ou vier inválido, o mod usa o que está dentro dele. O menu nunca quebra por isso.
 */
public final class RemoteConfig {

    /** Valores já validados. Texto vazio significa "não definido". */
    public record Data(String avisoPt, String avisoEn, String siteUrl, String discordUrl,
                       boolean usarFundoRemoto, String fundoUrl) {

        static final Data EMPTY = new Data("", "", "", "", false, "");

        /** Aviso no idioma do jogo (português se o idioma começar com "pt"; senão inglês, ou o que existir). */
        public String aviso(boolean portuguese) {
            String preferred = portuguese ? avisoPt : avisoEn;
            return !preferred.isEmpty() ? preferred : (portuguese ? avisoEn : avisoPt);
        }
    }

    /** Arquivos do mod só podem vir deste endereço (o bucket público "menu" do Supabase da configuração do menu). */
    static final String ASSET_PREFIX = MenuBackend.URL + "/storage/v1/object/public/menu/";

    private static final String QUERY = MenuBackend.URL
            + "/rest/v1/menu_config?select=aviso_pt,aviso_en,site_url,discord_url,usar_fundo_remoto,fundo_url&id=eq.1";
    private static final long MIN_INTERVAL_MS = 10 * 1000L;
    private static final int MAX_RESPONSE_BYTES = 64 * 1024;
    private static final int MAX_NOTICE_CHARS = 160;
    private static final int MAX_URL_CHARS = 300;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "LoucosCraft-remote-config");
        thread.setDaemon(true);
        return thread;
    });
    private static final AtomicBoolean FETCHING = new AtomicBoolean(false);

    private static volatile Data current = Data.EMPTY;
    private static volatile long lastFetch = 0;
    private static boolean cacheLoaded = false; // só a thread de rede mexe
    private static String lastJson = "";         // última resposta salva no disco (só a thread de rede mexe)

    private RemoteConfig() {
    }

    public static Data get() {
        return current;
    }

    /** Pede a configuração em segundo plano. Pode ser chamada à vontade: respeita o intervalo mínimo. */
    public static void refreshAsync() {
        long now = System.currentTimeMillis();
        if (lastFetch != 0 && now - lastFetch < MIN_INTERVAL_MS) {
            return;
        }
        if (!FETCHING.compareAndSet(false, true)) {
            return;
        }
        lastFetch = now;
        EXECUTOR.execute(() -> {
            try {
                load();
            } finally {
                FETCHING.set(false);
            }
        });
    }

    private static void load() {
        if (!cacheLoaded) {
            cacheLoaded = true;
            useCached(); // enquanto a rede responde, vale o último valor salvo
        }
        try {
            Http.Response response = Http.get(QUERY, Map.of("apikey", MenuBackend.PUBLIC_KEY),
                    MAX_RESPONSE_BYTES);
            if (response.status() != 200) {
                return; // por exemplo, a tabela ainda não foi criada: fica como está
            }
            String text = response.text();
            Data data = parse(text);
            if (data != null) {
                current = data;
                if (!text.equals(lastJson)) { // só regrava o arquivo quando algo mudou de verdade
                    lastJson = text;
                    saveCache(text);
                }
                RemoteAssets.onConfig(data);
            }
        } catch (Exception e) {
            LoucosCraftMenu.LOGGER.warn("Configuração remota indisponível ({})", e.getClass().getSimpleName());
        }
    }

    // ------------------------------------------------------------------
    // Leitura e validação
    // ------------------------------------------------------------------
    private static Data parse(String json) {
        try {
            JsonArray rows = JsonParser.parseString(json).getAsJsonArray();
            if (rows.isEmpty()) {
                return null;
            }
            JsonObject row = rows.get(0).getAsJsonObject();
            String fundo = assetUrl(string(row, "fundo_url"));
            boolean usarFundo = row.has("usar_fundo_remoto") && !row.get("usar_fundo_remoto").isJsonNull()
                    && row.get("usar_fundo_remoto").getAsBoolean();
            return new Data(
                    notice(string(row, "aviso_pt")),
                    notice(string(row, "aviso_en")),
                    httpsUrl(string(row, "site_url")),
                    httpsUrl(string(row, "discord_url")),
                    usarFundo && !fundo.isEmpty(),
                    fundo);
        } catch (Exception e) {
            return null; // resposta fora do formato esperado: ignorada
        }
    }

    private static String string(JsonObject object, String key) {
        if (!object.has(key) || object.get(key).isJsonNull()) {
            return "";
        }
        return object.get(key).getAsString();
    }

    /** Texto de aviso: sem caracteres de controle nem códigos de formatação, e com tamanho limitado. */
    private static String notice(String text) {
        StringBuilder clean = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c >= ' ' && c != '\u007f' && c != '\u00a7') {
                clean.append(c);
            }
        }
        String result = clean.toString().strip();
        return result.length() > MAX_NOTICE_CHARS ? result.substring(0, MAX_NOTICE_CHARS) : result;
    }

    /** Link para abrir no navegador: só https, sem espaços e de tamanho razoável. */
    static String httpsUrl(String url) {
        String value = url.strip();
        if (value.length() > MAX_URL_CHARS || !value.startsWith("https://") || value.length() <= "https://".length()) {
            return "";
        }
        for (char c : value.toCharArray()) {
            if (c <= ' ' || c == '\u007f') {
                return "";
            }
        }
        return value;
    }

    /** Endereço de arquivo: só vale se for do nosso bucket. Qualquer outro endereço é descartado. */
    static String assetUrl(String url) {
        String value = httpsUrl(url);
        if (!value.startsWith(ASSET_PREFIX) || value.contains("..") || value.length() == ASSET_PREFIX.length()) {
            return "";
        }
        return value;
    }

    // ------------------------------------------------------------------
    // Cópia no disco (para funcionar sem internet)
    // ------------------------------------------------------------------
    private static File cacheFile() {
        return new File(Minecraft.getInstance().gameDirectory, "loucoscraft_menu/config-remota.json");
    }

    private static void useCached() {
        try {
            File file = cacheFile();
            if (file.isFile() && file.length() <= MAX_RESPONSE_BYTES) {
                Data data = parse(Files.readString(file.toPath(), StandardCharsets.UTF_8));
                if (data != null) {
                    current = data;
                    RemoteAssets.onConfig(data);
                }
            }
        } catch (Exception e) {
            LoucosCraftMenu.LOGGER.warn("Cópia da configuração remota ilegível ({})", e.getClass().getSimpleName());
        }
    }

    private static void saveCache(String json) {
        try {
            File file = cacheFile();
            File folder = file.getParentFile();
            if (folder != null && !folder.isDirectory() && !folder.mkdirs()) {
                return;
            }
            Files.writeString(file.toPath(), json, StandardCharsets.UTF_8);
        } catch (Exception e) {
            LoucosCraftMenu.LOGGER.warn("Não foi possível salvar a configuração remota ({})", e.getClass().getSimpleName());
        }
    }
}
