package tungnn.tutor.java.foundation.collection;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Predicate;

public final class MapUtils {

    private MapUtils() {}

    public static boolean isEmpty(Map<?, ?> map) {
        return map == null || map.isEmpty();
    }

    public static <K, V> Map<K, V> nullToEmpty(Map<K, V> map) {
        return map == null ? Map.of() : map;
    }

    public static <K, V> V getOrDefault(Map<K, V> map, K key, V defaultValue) {
        if (map == null) {
            return defaultValue;
        }
        V value = map.get(key);
        return value != null ? value : defaultValue;
    }

    public static <K, V> Map<K, V> unmodifiableCopy(Map<? extends K, ? extends V> map) {
        // Map.copyOf loses insertion order and rejects null values
        return map == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(map));
    }

    public static <K, V> Map<V, K> invert(Map<K, V> map) {
        Objects.requireNonNull(map, "map must not be null");

        var result = new LinkedHashMap<V, K>();
        map.forEach((key, value) -> {
            if (result.containsKey(value)) {
                throw new IllegalArgumentException("Duplicate value: " + value);
            }
            result.put(value, key);
        });
        return Collections.unmodifiableMap(result);
    }

    public static <K, V> Map<K, V> filterKeys(Map<K, V> map, Predicate<? super K> predicate) {
        Objects.requireNonNull(predicate, "predicate must not be null");
        return filter(map, (key, value) -> predicate.test(key));
    }

    public static <K, V> Map<K, V> filterValues(Map<K, V> map, Predicate<? super V> predicate) {
        Objects.requireNonNull(predicate, "predicate must not be null");
        return filter(map, (key, value) -> predicate.test(value));
    }

    private static <K, V> Map<K, V> filter(Map<K, V> map, BiPredicate<K, V> predicate) {
        Objects.requireNonNull(map, "map must not be null");

        var result = new LinkedHashMap<K, V>();
        map.forEach((key, value) -> {
            if (predicate.test(key, value)) {
                result.put(key, value);
            }
        });
        return Collections.unmodifiableMap(result);
    }

    public static <K, V, R> Map<K, R> mapValues(Map<K, V> map, Function<? super V, ? extends R> mapper) {
        Objects.requireNonNull(map, "map must not be null");
        Objects.requireNonNull(mapper, "mapper must not be null");

        var result = new LinkedHashMap<K, R>();
        map.forEach((key, value) -> result.put(key, mapper.apply(value)));
        return Collections.unmodifiableMap(result);
    }

    public static <K, V> Map<K, V> merge(Map<K, V> first, Map<K, V> second, BinaryOperator<V> resolver) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        Objects.requireNonNull(resolver, "resolver must not be null");

        var result = new LinkedHashMap<K, V>(first);
        second.forEach((key, value) ->
                result.put(key, result.containsKey(key) ? resolver.apply(result.get(key), value) : value));
        return Collections.unmodifiableMap(result);
    }

    public static <K, V extends Comparable<? super V>> Map<K, V> sortByValue(Map<K, V> map) {
        return sortByValue(map, Comparator.naturalOrder());
    }

    public static <K, V> Map<K, V> sortByValue(Map<K, V> map, Comparator<? super V> comparator) {
        Objects.requireNonNull(map, "map must not be null");
        Objects.requireNonNull(comparator, "comparator must not be null");

        var result = new LinkedHashMap<K, V>();
        map.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(comparator))
                .forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return Collections.unmodifiableMap(result);
    }
}
