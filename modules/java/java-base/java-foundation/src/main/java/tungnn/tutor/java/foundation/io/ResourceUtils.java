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

    private static ClassLoader getClassLoader() {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        return (cl != null) ? cl : ResourceUtils.class.getClassLoader();
    }

    public static URL getResource(String resourceName) {
        Objects.requireNonNull(resourceName, "resourceName must not be null");
        return getClassLoader().getResource(resourceName);
    }

    public static InputStream getResourceAsStream(String resourceName) {
        Objects.requireNonNull(resourceName, "resourceName must not be null");
        return getClassLoader().getResourceAsStream(resourceName);
    }

    public static Optional<String> findResourceAsString(String resourceName) {
        try (InputStream in = getResourceAsStream(resourceName)) {
            if (in == null) {
                return Optional.empty();
            }
            return Optional.of(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read resource: " + resourceName, e);
        }
    }

    public static String getResourceAsString(String resourceName) {
        return findResourceAsString(resourceName)
                .orElseThrow(() -> new IllegalArgumentException("Resource not found: " + resourceName));
    }
}
