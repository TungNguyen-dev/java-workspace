package tungnn.tutor.java.infra.pipeline;

import java.util.Objects;

public record ContextKey<T>(String name, Class<T> type) {

    public ContextKey {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(type, "type must not be null");
    }

    public static <T> ContextKey<T> of(String name, Class<T> type) {
        return new ContextKey<>(name, type);
    }
}
