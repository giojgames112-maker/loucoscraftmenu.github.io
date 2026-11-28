package com.loucoscraft.menu.remote;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Map;

import com.loucoscraft.menu.LoucosCraftMenu;
import net.minecraft.client.Minecraft;

/**
 * Baixa e guarda os arquivos que a configuração remota aponta (por enquanto, a imagem de fundo).
 *
 * Regras:
 * - só vem do bucket "menu" do Supabase da configuração do menu (RemoteConfig já descartou qualquer outro endereço);
 * - só PNG ou JPEG, conferido pelos primeiros bytes do arquivo, de até 4 MB;
 * - o arquivo fica no disco com nome derivado do endereço. Se você enviar uma imagem NOVA com nome
 *   NOVO, o endereço muda e ela é baixada; se trocar o conteúdo mantendo o nome, o mod não percebe.
 *   Por isso: ao trocar o fundo, use sempre um nome de arquivo novo.
 * - nada do que é baixado é executado: é só lido como imagem.
 */
public final class RemoteAssets {

    private static final int MAX_IMAGE_BYTES = 4 * 1024 * 1024;

    private static volatile byte[] pendingBackground = null;
    private static String loadedBackgroundUrl = ""; // só a thread de rede mexe

    private RemoteAssets() {
    }

    /** Chamado pela thread de rede quando chega uma configuração nova. */
    static void onConfig(RemoteConfig.Data data) {
        if (!data.usarFundoRemoto() || data.fundoUrl().isEmpty()) {
            return;
        }
        String url = data.fundoUrl();
        if (url.equals(loadedBackgroundUrl)) {
            return; // já está em uso
        }
        try {
            File cached = cacheFile(url);
            byte[] bytes = null;
            if (cached.isFile() && cached.length() <= MAX_IMAGE_BYTES) {
                bytes = Files.readAllBytes(cached.toPath());
            }
            if (bytes == null || !looksLikeImage(bytes)) {
                Http.Response response = Http.get(url, Map.of("apikey", MenuBackend.PUBLIC_KEY), MAX_IMAGE_BYTES);
                if (response.status() != 200 || !looksLikeImage(response.body())) {
                    return;
                }
                bytes = response.body();
                File folder = cached.getParentFile();
                if (folder != null && (folder.isDirectory() || folder.mkdirs())) {
                    Files.write(cached.toPath(), bytes);
                }
            }
            pendingBackground = bytes;
            loadedBackgroundUrl = url;
        } catch (Exception e) {
            LoucosCraftMenu.LOGGER.warn("Não foi possível obter o fundo remoto ({})", e.getClass().getSimpleName());
        }
    }

    /** Entrega (uma vez só) a imagem nova de fundo para quem desenha. Devolve null se não há novidade. */
    public static byte[] takeBackground() {
        byte[] bytes = pendingBackground;
        if (bytes != null) {
            pendingBackground = null;
        }
        return bytes;
    }

    private static boolean looksLikeImage(byte[] data) {
        if (data.length < 8) {
            return false;
        }
        boolean png = (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G';
        boolean jpeg = (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF;
        return png || jpeg;
    }

    private static File cacheFile(String url) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            name.append(String.format("%02x", hash[i]));
        }
        return new File(Minecraft.getInstance().gameDirectory, "loucoscraft_menu/cache/fundo_" + name + ".img");
    }
}
