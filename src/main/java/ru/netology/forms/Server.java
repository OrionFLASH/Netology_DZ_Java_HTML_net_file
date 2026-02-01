package ru.netology.forms;

import java.io.ByteArrayInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * HTTP-сервер с пулом потоков и регистрацией хендлеров по методу и пути.
 * Поиск хендлера выполняется по пути без Query String (например, "/messages" обрабатывает "/messages?last=10").
 */
public final class Server {

    private static final int THREAD_POOL_SIZE = 64;

    /** Ключ: метод, значение: карта путь → хендлер. Потокобезопасно. */
    private final Map<String, Map<String, Handler>> handlers = new ConcurrentHashMap<>();
    private final ExecutorService pool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);

    /**
     * Регистрирует обработчик для заданного метода и пути.
     * Путь задаётся без Query String; запросы с query к этому пути направляются в этот хендлер.
     *
     * @param method  HTTP-метод (GET, POST и т. д.)
     * @param path    путь без query (например, "/messages")
     * @param handler обработчик
     */
    public void addHandler(String method, String path, Handler handler) {
        handlers.computeIfAbsent(method, m -> new ConcurrentHashMap<>()).put(path, handler);
    }

    /**
     * Запускает сервер на указанном порту. Каждое подключение обрабатывается в потоке из пула.
     *
     * @param port порт для прослушивания
     * @throws IOException при ошибке создания сокета или приёма подключений
     */
    public void listen(int port) throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            while (true) {
                Socket socket = serverSocket.accept();
                pool.submit(() -> handleConnection(socket));
            }
        }
    }

    private void handleConnection(Socket socket) {
        try (socket;
             InputStream in = socket.getInputStream();
             BufferedOutputStream out = new BufferedOutputStream(socket.getOutputStream())) {

            Request request = parseRequest(in);
            if (request == null) {
                sendBadRequest(out);
                return;
            }

            Handler handler = findHandler(request.getMethod(), request.getPath());
            if (handler != null) {
                handler.handle(request, out);
            } else {
                sendNotFound(out);
            }
        } catch (IOException e) {
            // соединение закрыто или ошибка ввода-вывода
        }
    }

    /**
     * Ищет хендлер по методу и пути (без Query String).
     */
    private Handler findHandler(String method, String path) {
        Map<String, Handler> byPath = handlers.get(method);
        if (byPath == null) return null;
        return byPath.get(path);
    }

    private static final int MAX_HEADERS_AND_BODY = 1024 * 1024; // 1 МБ

    /**
     * Парсит первую строку и заголовки, собирает тело и создаёт Request.
     * Читает сырые байты до разделителя \\r\\n\\r\\n, затем тело по Content-Length или до лимита.
     */
    private Request parseRequest(InputStream in) throws IOException {
        byte[] raw = readUntilEndOrLimit(in, MAX_HEADERS_AND_BODY);
        if (raw.length == 0) return null;

        int headerEnd = indexOf(raw, "\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        if (headerEnd < 0) headerEnd = raw.length;

        String headerBlock = new String(raw, 0, headerEnd, StandardCharsets.UTF_8);
        String[] lines = headerBlock.split("\r\n");
        if (lines.length == 0) return null;

        String[] parts = lines[0].split(" ", 3);
        if (parts.length < 3) return null;
        String method = parts[0];
        String pathWithQuery = parts[1];

        Map<String, String> headers = new HashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon > 0) {
                String name = lines[i].substring(0, colon).trim().toLowerCase();
                String value = lines[i].substring(colon + 1).trim();
                headers.put(name, value);
            }
        }

        int bodyStart = headerEnd + 4;
        int bodyInBuffer = Math.max(0, raw.length - bodyStart);
        String contentLengthStr = headers.get("content-length");
        int contentLength = contentLengthStr != null ? parseIntSafe(contentLengthStr, -1) : -1;
        byte[] body;
        if (contentLength > 0 && bodyInBuffer < contentLength && bodyStart <= raw.length) {
            // Добиваем чтение тела до Content-Length
            java.io.ByteArrayOutputStream fullBody = new java.io.ByteArrayOutputStream(contentLength);
            if (bodyInBuffer > 0) {
                fullBody.write(raw, bodyStart, bodyInBuffer);
            }
            int remaining = contentLength - bodyInBuffer;
            byte[] buf = new byte[Math.min(8192, remaining)];
            while (remaining > 0) {
                int toRead = Math.min(buf.length, remaining);
                int n = in.read(buf, 0, toRead);
                if (n <= 0) break;
                fullBody.write(buf, 0, n);
                remaining -= n;
            }
            body = fullBody.toByteArray();
        } else {
            body = bodyStart <= raw.length
                    ? java.util.Arrays.copyOfRange(raw, bodyStart, raw.length)
                    : new byte[0];
        }
        InputStream bodyStream = new ByteArrayInputStream(body);
        return new Request(method, pathWithQuery, headers, bodyStream);
    }

    private static int parseIntSafe(String s, int defaultValue) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static int indexOf(byte[] source, byte[] target) {
        if (target.length == 0) return 0;
        for (int i = 0; i <= source.length - target.length; i++) {
            boolean found = true;
            for (int j = 0; j < target.length; j++) {
                if (source[i + j] != target[j]) {
                    found = false;
                    break;
                }
            }
            if (found) return i;
        }
        return -1;
    }

    /** Читает из потока до появления разделителя заголовков \\r\\n\\r\\n или до лимита байт. */
    private static byte[] readUntilEndOrLimit(InputStream in, int limit) throws IOException {
        byte[] sep = "\r\n\r\n".getBytes(StandardCharsets.UTF_8);
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while (baos.size() < limit && (n = in.read(buf, 0, Math.min(buf.length, limit - baos.size()))) != -1) {
            baos.write(buf, 0, n);
            byte[] all = baos.toByteArray();
            if (indexOf(all, sep) >= 0) break;
        }
        return baos.toByteArray();
    }

    private void sendBadRequest(BufferedOutputStream out) throws IOException {
        String response = "HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
        out.write(response.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private void sendNotFound(BufferedOutputStream out) throws IOException {
        String body = "404 Not Found";
        String response = "HTTP/1.1 404 Not Found\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + body.getBytes(StandardCharsets.UTF_8).length + "\r\nConnection: close\r\n\r\n" + body;
        out.write(response.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }
}
