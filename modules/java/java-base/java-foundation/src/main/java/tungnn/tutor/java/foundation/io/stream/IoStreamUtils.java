package tungnn.tutor.java.foundation.io.stream;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

public final class IoStreamUtils {

    private IoStreamUtils() {}

    public static long copy(InputStream in, OutputStream out) {
        Objects.requireNonNull(in, "in must not be null");
        Objects.requireNonNull(out, "out must not be null");
        // The streams are left open, the caller owns them
        try {
            return in.transferTo(out);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to copy stream", e);
        }
    }

    public static byte[] readAllBytes(InputStream in) {
        Objects.requireNonNull(in, "in must not be null");
        try {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read stream", e);
        }
    }

    public static String toString(InputStream in, Charset charset) {
        Objects.requireNonNull(charset, "charset must not be null");
        return new String(readAllBytes(in), charset);
    }

    public static List<String> readLines(InputStream in) {
        return readLines(in, StandardCharsets.UTF_8);
    }

    public static List<String> readLines(InputStream in, Charset charset) {
        Objects.requireNonNull(in, "in must not be null");
        Objects.requireNonNull(charset, "charset must not be null");
        return new BufferedReader(new InputStreamReader(in, charset)).lines().toList();
    }

    public static InputStream toInputStream(String text) {
        return toInputStream(text, StandardCharsets.UTF_8);
    }

    public static InputStream toInputStream(String text, Charset charset) {
        Objects.requireNonNull(text, "text must not be null");
        Objects.requireNonNull(charset, "charset must not be null");
        return new ByteArrayInputStream(text.getBytes(charset));
    }

    public static void closeQuietly(AutoCloseable... closeables) {
        if (closeables == null) {
            return;
        }
        for (var closeable : closeables) {
            if (closeable == null) {
                continue;
            }
            try {
                closeable.close();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception _) {
                // Best-effort cleanup, a failing close must not stop the remaining ones
            }
        }
    }
}
