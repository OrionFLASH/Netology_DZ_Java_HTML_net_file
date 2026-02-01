package ru.netology.forms;

import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.FileItemFactory;
import org.apache.commons.fileupload.FileUpload;
import org.apache.commons.fileupload.FileUploadException;
import org.apache.commons.fileupload.RequestContext;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Разбор тела запроса в формате multipart/form-data с помощью Apache Commons FileUpload.
 * Преобразует части в объекты {@link Part} (поля и файлы).
 */
final class MultipartParser {

    private MultipartParser() {
    }

    /**
     * Парсит тело запроса по заголовку Content-Type и массиву байтов.
     *
     * @param contentType значение заголовка Content-Type (должно содержать boundary=...)
     * @param body        тело запроса
     * @return список частей (поля и файлы)
     */
    static List<Part> parse(String contentType, byte[] body) {
        if (body == null || body.length == 0) {
            return List.of();
        }
        RequestContext context = new ByteArrayRequestContext(contentType, body);
        FileItemFactory factory = new DiskFileItemFactory();
        FileUpload upload = new FileUpload(factory);
        try {
            List<FileItem> items = upload.parseRequest(context);
            List<Part> result = new ArrayList<>(items.size());
            for (FileItem item : items) {
                String name = item.getFieldName();
                String filename = item.isFormField() ? null : item.getName();
                if (filename != null && filename.contains("\\")) {
                    filename = filename.substring(filename.lastIndexOf('\\') + 1);
                }
                byte[] content = item.get();
                if (content == null) content = new byte[0];
                String itemContentType = item.getContentType();
                result.add(new Part(name, filename, content, itemContentType));
            }
            return result;
        } catch (FileUploadException e) {
            return List.of();
        }
    }

    /**
     * Минимальная реализация RequestContext для передачи байтов и Content-Type в FileUpload.
     */
    private static final class ByteArrayRequestContext implements RequestContext {
        private final String contentType;
        private final byte[] body;

        ByteArrayRequestContext(String contentType, byte[] body) {
            this.contentType = contentType;
            this.body = body;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            return new ByteArrayInputStream(body);
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public String getCharacterEncoding() {
            return "UTF-8";
        }
    }
}
