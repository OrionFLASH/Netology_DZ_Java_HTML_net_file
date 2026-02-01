package ru.netology.forms;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Точка входа: запуск HTTP-сервера с хендлерами для GET/POST /messages.
 * Демонстрирует работу Query-параметров, x-www-form-urlencoded и multipart/form-data.
 */
public class Main {

    public static void main(String[] args) throws IOException {
        final var server = new Server();

        server.addHandler("GET", "/messages", (request, responseStream) -> {
            Optional<String> last = request.getQueryParam("last");
            String body = "GET /messages. Query last=" + last.orElse("(нет)");
            sendOk(responseStream, "text/plain", body);
        });

        server.addHandler("POST", "/messages", (request, responseStream) -> {
            Optional<String> text = request.getPostParam("text");
            if (text.isEmpty()) {
                text = request.getPart("text").map(p -> new String(p.getContent(), StandardCharsets.UTF_8));
            }
            String body = "POST /messages. text=" + text.orElse("(нет)");
            sendOk(responseStream, "text/plain", body);
        });

        server.listen(9999);
    }

    private static void sendOk(BufferedOutputStream out, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String response = "HTTP/1.1 200 OK\r\nContent-Type: " + contentType + "; charset=utf-8\r\nContent-Length: " + bytes.length + "\r\nConnection: close\r\n\r\n";
        out.write(response.getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.flush();
    }
}
