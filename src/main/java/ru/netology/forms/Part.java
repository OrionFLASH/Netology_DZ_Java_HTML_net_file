package ru.netology.forms;

import java.util.Optional;

/**
 * Представление одной части тела запроса multipart/form-data.
 * Часть может быть обычным полем формы или загруженным файлом.
 */
public final class Part {

    private final String name;
    private final String filename;
    private final byte[] content;
    private final String contentType;

    /**
     * @param name       имя поля (атрибут name)
     * @param filename   имя файла из Content-Disposition или null для обычного поля
     * @param content    содержимое в байтах
     * @param contentType значение заголовка Content-Type части или null
     */
    public Part(String name, String filename, byte[] content, String contentType) {
        this.name = name;
        this.filename = filename;
        this.content = content != null ? content : new byte[0];
        this.contentType = contentType;
    }

    /** Имя поля формы. */
    public String getName() {
        return name;
    }

    /** Имя файла, если часть — загруженный файл; пустой Optional для обычного поля. */
    public Optional<String> getFilename() {
        return Optional.ofNullable(filename);
    }

    /** Признак того, что часть является файлом (есть filename). */
    public boolean isFile() {
        return filename != null && !filename.isEmpty();
    }

    /** Содержимое части в байтах. */
    public byte[] getContent() {
        return content;
    }

    /** Content-Type части, если задан. */
    public Optional<String> getContentType() {
        return Optional.ofNullable(contentType);
    }
}
