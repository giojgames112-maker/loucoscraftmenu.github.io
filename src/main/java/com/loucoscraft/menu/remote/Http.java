package com.loucoscraft.menu.remote;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Pedido GET simples, com limite de tamanho. Não segue redirecionamentos: o endereço pedido é o endereço
 * respondido, então um servidor não consegue mandar o mod para outro lugar.
 */
final class Http {

    /** status -1 significa "resposta maior que o limite" (descartada). */
    record Response(int status, byte[] body) {
        String text() {
            return new String(body, StandardCharsets.UTF_8);
        }
    }

    private Http() {
    }

    static Response get(String url, Map<String, String> headers, int maxBytes) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(8_000);
            connection.setReadTimeout(15_000);
            connection.setInstanceFollowRedirects(false);
            headers.forEach(connection::setRequestProperty);

            int status = connection.getResponseCode();
            InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            byte[] data = in == null ? new byte[0] : in.readNBytes(maxBytes + 1);
            if (data.length > maxBytes) {
                return new Response(-1, new byte[0]);
            }
            return new Response(status, data);
        } finally {
            connection.disconnect();
        }
    }
}
