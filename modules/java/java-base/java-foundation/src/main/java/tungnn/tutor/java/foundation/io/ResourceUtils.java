package tungnn.tutor.java.foundation.io;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

public final class ResourceUtils {

    private ResourceUtils() {}

    public static Optional<URL> findResource(String resourcePath) {
        requirePath(resourcePath);
        return Optional.ofNullable(getClassLoader().getResource(resourcePath));
    }

    public static Optional<InputStream> findResourceAsStream(String resourcePath) {
        requirePath(resourcePath);
        return Optional.ofNullable(getClassLoader().getResourceAsStream(resourcePath));
    }

    public static Optional<String> findResourceAsString(String resourcePath) {
        return findResourceAsStream(resourcePath).map(stream -> {
            try (stream) {
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to read resource: " + resourcePath, e);
            }
        });
    }

    public static URL getResource(String resourcePath) {
        return findResource(resourcePath).orElseThrow(() -> notFound(resourcePath));
    }

    public static InputStream getResourceAsStream(String resourcePath) {
        return findResourceAsStream(resourcePath).orElseThrow(() -> notFound(resourcePath));
    }

    public static String getResourceAsString(String resourcePath) {
        return findResourceAsString(resourcePath).orElseThrow(() -> notFound(resourcePath));
    }

    private static ClassLoader getClassLoader() {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        return (cl != null) ? cl : ResourceUtils.class.getClassLoader();
    }

    private static void requirePath(String resourcePath) {
        Objects.requireNonNull(resourcePath, "resourcePath must not be null");
        // A blank path would resolve to the classpath root
        if (resourcePath.isBlank()) {
            throw new IllegalArgumentException("resourcePath must not be blank");
        }
    }

    private static IllegalArgumentException notFound(String resourcePath) {
        return new IllegalArgumentException("Resource not found: " + resourcePath);
    }
}
