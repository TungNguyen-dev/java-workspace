package tungnn.tutor.java.foundation.lang;

import java.lang.reflect.Array;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ObjectUtils {

    private ObjectUtils() {}

    public static <T> T defaultIfNull(T value, T defaultValue) {
        return value != null ? value : defaultValue;
    }

    @SafeVarargs
    public static <T> Optional<T> firstNonNull(T... values) {
        return values == null
                ? Optional.empty()
                : Arrays.stream(values).filter(Objects::nonNull).findFirst();
    }

    public static boolean allNull(Object... values) {
        return values == null || Arrays.stream(values).allMatch(Objects::isNull);
    }

    public static boolean anyNull(Object... values) {
        return values == null || Arrays.stream(values).anyMatch(Objects::isNull);
    }

    public static boolean isEmpty(Object value) {
        return switch (value) {
            case null -> true;
            case CharSequence text -> text.isEmpty();
            case Collection<?> collection -> collection.isEmpty();
            case Map<?, ?> map -> map.isEmpty();
            case Optional<?> optional -> optional.isEmpty();
            // Array.getLength also handles primitive arrays, which cannot be cast to Object[]
            default -> value.getClass().isArray() && Array.getLength(value) == 0;
        };
    }

    public static <T extends CharSequence> T requireNonBlank(T value, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.toString().isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    public static <T> T requireNonEmpty(T value, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (isEmpty(value)) {
            throw new IllegalArgumentException(name + " must not be empty");
        }
        return value;
    }

    public static <T extends Comparable<? super T>> T requireInRange(T value, T min, T max, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
        return value;
    }

    public static void requireTrue(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
