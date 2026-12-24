package tungnn.tutor.java.foundation.collection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SequencedCollection;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;

public final class CollectionUtils {

    private CollectionUtils() {}

    public static boolean isEmpty(Collection<?> collection) {
        return collection == null || collection.isEmpty();
    }

    public static boolean isNotEmpty(Collection<?> collection) {
        return !isEmpty(collection);
    }

    public static <T> List<T> nullToEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    public static <T> Set<T> nullToEmpty(Set<T> set) {
        return set == null ? Set.of() : set;
    }

    public static <T> Optional<T> first(SequencedCollection<T> collection) {
        return isEmpty(collection) ? Optional.empty() : Optional.ofNullable(collection.getFirst());
    }

    public static <T> Optional<T> last(SequencedCollection<T> collection) {
        return isEmpty(collection) ? Optional.empty() : Optional.ofNullable(collection.getLast());
    }

    public static <T> List<List<T>> chunk(List<T> list, int size) {
        Objects.requireNonNull(list, "list must not be null");
        if (size <= 0) {
            throw new IllegalArgumentException("size must be greater than 0");
        }
        int chunks = Math.ceilDiv(list.size(), size);
        return IntStream.range(0, chunks)
                .mapToObj(i -> {
                    int from = i * size;
                    return unmodifiableCopy(list.subList(from, from + Math.min(size, list.size() - from)));
                })
                .toList();
    }

    public static <T> Map<Boolean, List<T>> partition(Collection<T> collection, Predicate<? super T> predicate) {
        Objects.requireNonNull(predicate, "predicate must not be null");
        return groupBy(collection, predicate::test, List.of(true, false));
    }

    public static <T, K> Map<K, List<T>> groupBy(Collection<T> collection, Function<? super T, ? extends K> keyFn) {
        return groupBy(collection, keyFn, List.of());
    }

    private static <T, K> Map<K, List<T>> groupBy(
            Collection<T> collection, Function<? super T, ? extends K> keyFn, List<K> initialKeys) {
        Objects.requireNonNull(collection, "collection must not be null");
        Objects.requireNonNull(keyFn, "keyFn must not be null");

        var groups = new LinkedHashMap<K, List<T>>();
        initialKeys.forEach(key -> groups.put(key, new ArrayList<>()));
        for (var item : collection) {
            groups.computeIfAbsent(keyFn.apply(item), key -> new ArrayList<>()).add(item);
        }
        groups.replaceAll((key, items) -> Collections.unmodifiableList(items));
        return Collections.unmodifiableMap(groups);
    }

    public static <T> List<T> distinctBy(Collection<T> collection, Function<? super T, ?> keyFn) {
        Objects.requireNonNull(collection, "collection must not be null");
        Objects.requireNonNull(keyFn, "keyFn must not be null");

        var seen = new HashSet<>();
        return unmodifiableCopy(
                collection.stream().filter(item -> seen.add(keyFn.apply(item))).toList());
    }

    public static <T, K> Map<K, T> toMap(Collection<T> collection, Function<? super T, ? extends K> keyFn) {
        Objects.requireNonNull(collection, "collection must not be null");
        Objects.requireNonNull(keyFn, "keyFn must not be null");

        var result = new LinkedHashMap<K, T>();
        for (var item : collection) {
            K key = keyFn.apply(item);
            if (result.containsKey(key)) {
                throw new IllegalArgumentException("Duplicate key: " + key);
            }
            result.put(key, item);
        }
        return Collections.unmodifiableMap(result);
    }

    public static <T> Set<T> union(Collection<? extends T> first, Collection<? extends T> second) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        var result = new LinkedHashSet<T>(first);
        result.addAll(second);
        return Collections.unmodifiableSet(result);
    }

    public static <T> Set<T> intersection(Collection<? extends T> first, Collection<?> second) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        var result = new LinkedHashSet<T>(first);
        result.retainAll(new HashSet<>(second));
        return Collections.unmodifiableSet(result);
    }

    public static <T> Set<T> difference(Collection<? extends T> first, Collection<?> second) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        var result = new LinkedHashSet<T>(first);
        result.removeAll(new HashSet<>(second));
        return Collections.unmodifiableSet(result);
    }

    public static <T> List<T> flatten(Collection<? extends Collection<? extends T>> collections) {
        Objects.requireNonNull(collections, "collections must not be null");

        var result = new ArrayList<T>();
        collections.stream().filter(Objects::nonNull).forEach(result::addAll);
        return Collections.unmodifiableList(result);
    }

    public static <T> List<T> unmodifiableCopy(Collection<? extends T> collection) {
        // List.copyOf rejects null elements, which source collections may legitimately contain
        return collection == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(collection));
    }
}
