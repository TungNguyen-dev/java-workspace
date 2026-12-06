package tungnn.tutor.java.testing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

public final class FixtureUtils {

    private FixtureUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String read(String name) {
        var loader = Thread.currentThread().getContextClassLoader();
        if (loader == null) {
            loader = FixtureUtils.class.getClassLoader();
        }
        try (var in = loader.getResourceAsStream("fixtures/" + name)) {
            if (in == null) {
                throw new IllegalArgumentException("Missing fixture " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
