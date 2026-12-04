package mas;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class Hashing {
    static final class Result {
        final long size;
        final String sha256;

        Result(long size, String sha256) {
            this.size = size;
            this.sha256 = sha256;
        }
    }

    private Hashing() {}

    static Result digest(InputStream input) throws IOException {
        return copy(input, null);
    }

    static Result copy(InputStream input, OutputStream output) throws IOException {
        return copy(input, output, Long.MAX_VALUE);
    }

    static Result copy(InputStream input, OutputStream output, long maxBytes) throws IOException {
        MessageDigest digest = sha256();

        byte[] buffer = new byte[8192];
        long size = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (size > maxBytes - read) throw new IOException("Input exceeds the allowed size.");
            if (output != null) output.write(buffer, 0, read);
            digest.update(buffer, 0, read);
            size += read;
        }
        return new Result(size, hex(digest.digest()));
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available.", e);
        }
    }

    static String hex(byte[] value) {
        StringBuilder result = new StringBuilder(value.length * 2);
        for (byte b : value) result.append(String.format("%02x", b & 0xff));
        return result.toString();
    }
}
