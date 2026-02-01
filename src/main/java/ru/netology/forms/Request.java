package ru.netology.forms;

import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.net.URLEncodedUtils;
import org.apache.hc.core5.net.WWWFormCodec;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Модель HTTP-запроса: метод, путь (без query), заголовки, тело,
 * параметры Query String, параметры тела x-www-form-urlencoded и части multipart/form-data.
 */
public final class Request {

    private final String method;
    /** Путь без Query String (для поиска хендлера). */
    private final String path;
    private final Map<String, String> headers;
    private final InputStream bodyStream;
    /** Тело запроса, прочитанное в память (для разбора post/multipart). */
    private byte[] bodyBytes;
    /** Параметры из Query String (разобранные при создании). */
    private final Map<String, List<String>> queryParams;
    /** Параметры из тела x-www-form-urlencoded (лениво разбираются при первом обращении). */
    private Map<String, List<String>> postParams;
    /** Части multipart/form-data (лениво разбираются при первом обращении). */
    private List<Part> parts;

    public Request(
            String method,
            String pathWithQuery,
            Map<String, String> headers,
            InputStream bodyStream
    ) {
        this.method = method;
        this.headers = headers != null ? Map.copyOf(headers) : Map.of();
        this.bodyStream = bodyStream;

        // Разделяем путь и Query String: путь без query для поиска хендлера
        int q = pathWithQuery.indexOf('?');
        if (q >= 0) {
            this.path = pathWithQuery.substring(0, q);
            String queryString = pathWithQuery.substring(q + 1);
            List<NameValuePair> pairs = URLEncodedUtils.parse(queryString, StandardCharsets.UTF_8);
            this.queryParams = pairs.stream()
                    .collect(Collectors.groupingBy(
                            NameValuePair::getName,
                            Collectors.mapping(NameValuePair::getValue, Collectors.toList())
                    ));
        } else {
            this.path = pathWithQuery;
            this.queryParams = Map.of();
        }
    }

    public String getMethod() {
        return method;
    }

    /** Путь запроса без Query String (для сопоставления с хендлерами). */
    public String getPath() {
        return path;
    }

    public Map<String, String> getHeaders() {
        return headers;
    }

    /**
     * Возвращает значение первого параметра Query String с заданным именем.
     * Соответствует документации URLEncodedUtils: параметров с одним именем может быть несколько.
     */
    public Optional<String> getQueryParam(String name) {
        List<String> values = queryParams.getOrDefault(name, List.of());
        return values.isEmpty() ? Optional.empty() : Optional.of(values.get(0));
    }

    /**
     * Возвращает все параметры Query String: имя → список значений
     * (для поддержки нескольких значений с одним именем).
     */
    public Map<String, List<String>> getQueryParams() {
        return Collections.unmodifiableMap(queryParams);
    }

    /**
     * Возвращает значение первого параметра тела запроса (x-www-form-urlencoded) с заданным именем.
     * Форма может содержать несколько полей с одинаковым именем.
     */
    public Optional<String> getPostParam(String name) {
        ensurePostParamsParsed();
        List<String> values = postParams.getOrDefault(name, List.of());
        return values.isEmpty() ? Optional.empty() : Optional.of(values.get(0));
    }

    /**
     * Возвращает все параметры тела запроса (x-www-form-urlencoded): имя → список значений.
     */
    public Map<String, List<String>> getPostParams() {
        ensurePostParamsParsed();
        return Collections.unmodifiableMap(postParams);
    }

    private void ensurePostParamsParsed() {
        if (postParams != null) return;
        byte[] body = readBodyOnce();
        if (body == null || body.length == 0) {
            postParams = Map.of();
            return;
        }
        String contentType = headers.getOrDefault("content-type", "").split(";")[0].trim().toLowerCase();
        if ("application/x-www-form-urlencoded".equals(contentType)) {
            List<NameValuePair> pairs = WWWFormCodec.parse(
                    new String(body, StandardCharsets.UTF_8),
                    StandardCharsets.UTF_8
            );
            postParams = pairs.stream()
                    .collect(Collectors.groupingBy(
                            NameValuePair::getName,
                            Collectors.mapping(NameValuePair::getValue, Collectors.toList())
                    ));
        } else {
            postParams = Map.of();
        }
    }

    /**
     * Возвращает первую часть multipart с заданным именем.
     */
    public Optional<Part> getPart(String name) {
        ensureMultipartParsed();
        return parts.stream().filter(p -> name.equals(p.getName())).findFirst();
    }

    /**
     * Возвращает все части multipart/form-data (и поля, и файлы).
     */
    public List<Part> getParts() {
        ensureMultipartParsed();
        return List.copyOf(parts);
    }

    private void ensureMultipartParsed() {
        if (parts != null) return;
        byte[] body = readBodyOnce();
        if (body == null || body.length == 0) {
            parts = List.of();
            return;
        }
        String contentType = headers.getOrDefault("content-type", "");
        if (!contentType.toLowerCase().startsWith("multipart/form-data")) {
            parts = List.of();
            return;
        }
        parts = MultipartParser.parse(contentType, body);
    }

    private synchronized byte[] readBodyOnce() {
        if (bodyBytes != null) return bodyBytes;
        if (bodyStream == null) return null;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = bodyStream.read(buf)) != -1) {
                baos.write(buf, 0, n);
            }
            bodyBytes = baos.toByteArray();
        } catch (IOException e) {
            bodyBytes = new byte[0];
        }
        return bodyBytes;
    }
}
