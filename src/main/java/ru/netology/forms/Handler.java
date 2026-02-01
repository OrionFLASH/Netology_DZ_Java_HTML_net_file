package ru.netology.forms;

import java.io.BufferedOutputStream;
import java.io.IOException;

/**
 * Функциональный интерфейс обработчика HTTP-запроса.
 * Один метод: обработка запроса и запись ответа в поток.
 */
@FunctionalInterface
public interface Handler {

    /**
     * Обрабатывает запрос и пишет ответ в переданный поток.
     *
     * @param request       разобранный запрос (метод, путь, заголовки, тело, query/post/parts)
     * @param responseStream поток ответа (обёрнутый OutputStream сокета)
     */
    void handle(Request request, BufferedOutputStream responseStream) throws IOException;
}
