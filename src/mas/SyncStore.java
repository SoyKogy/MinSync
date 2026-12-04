package mas;

import arc.struct.Seq;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

interface SyncStore {
    InputStream read(String path) throws IOException;

    OutputStream write(String path, String mimeType) throws IOException;

    boolean exists(String path) throws IOException;

    long size(String path) throws IOException;

    Seq<String> list(String path) throws IOException;

    void delete(String path) throws IOException;

    default String readString(String path) throws IOException {
        return readString(path, 64 * 1024);
    }

    default String readString(String path, int maxBytes) throws IOException {
        try (InputStream input = read(path); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            int size = 0;
            while ((read = input.read(buffer)) != -1) {
                if (size > maxBytes - read) throw new IOException("Text file exceeds the allowed size: " + path);
                output.write(buffer, 0, read);
                size += read;
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    default void writeString(String path, String value) throws IOException {
        try (OutputStream output = write(path, path.endsWith(".txt") ? "text/plain" : "application/json")) {
            output.write(value.getBytes(StandardCharsets.UTF_8));
        }
    }
}
