package tungnn.tutor.java.foundation.collection;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Gatherers;
import java.util.stream.Stream;

public final class ChunkUtils {

    private ChunkUtils() {}

    public static <E> List<List<E>> chunkCollection(Collection<? extends E> collection, int size) {
        return ChunkUtils.<E>chunkCollectionAsStream(collection, size).toList();
    }

    public static <E> List<List<E>> chunkList(List<? extends E> list, int size) {
        return ChunkUtils.<E>chunkListAsStream(list, size).toList();
    }

    public static <E> List<Set<E>> chunkSet(Set<? extends E> set, int size) {
        return ChunkUtils.<E>chunkSetAsStream(set, size).toList();
    }

    public static <K, V> List<Map<K, V>> chunkMap(Map<? extends K, ? extends V> map, int size) {
        return ChunkUtils.<K, V>chunkMapAsStream(map, size).toList();
    }

    public static <E> Stream<List<E>> chunkCollectionAsStream(Collection<? extends E> collection, int size) {
        Objects.requireNonNull(collection, "collection must not be null");
        requirePositive(size);
        return windows(collection, size);
    }

    public static <E> Stream<List<E>> chunkListAsStream(List<? extends E> list, int size) {
        Objects.requireNonNull(list, "list must not be null");
        requirePositive(size);
        return windows(list, size);
    }

    public static <E> Stream<Set<E>> chunkSetAsStream(Set<? extends E> set, int size) {
        Objects.requireNonNull(set, "set must not be null");
        requirePositive(size);
        return ChunkUtils.<E>windows(set, size).map(window -> Collections.unmodifiableSet(new LinkedHashSet<>(window)));
    }

    public static <K, V> Stream<Map<K, V>> chunkMapAsStream(Map<? extends K, ? extends V> map, int size) {
        Objects.requireNonNull(map, "map must not be null");
        requirePositive(size);
        return windows(map.entrySet(), size)
                .map(window -> MapUtils.<K, V>unmodifiableCopy(window.stream()
                        // Collectors.toMap rejects null values
                        .collect(
                                LinkedHashMap<K, V>::new,
                                (result, entry) -> result.put(entry.getKey(), entry.getValue()),
                                LinkedHashMap::putAll)));
    }

    public static <E> List<List<E>> chunkStream(Stream<E> stream, int size) {
        return chunkStreamAsStream(stream, size).toList();
    }

    public static <E> Stream<List<E>> chunkStreamAsStream(Stream<E> stream, int size) {
        Objects.requireNonNull(stream, "stream must not be null");
        requirePositive(size);
        return stream.gather(Gatherers.windowFixed(size));
    }

    private static <E> Stream<List<E>> windows(Collection<? extends E> collection, int size) {
        // Deferred so that the window is capped by the size at consumption time, not to over-allocate for a huge size
        return Stream.of(collection)
                .flatMap(source ->
                        source.stream().gather(Gatherers.<E>windowFixed(Math.max(1, Math.min(size, source.size())))));
    }

    private static void requirePositive(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("size must be greater than 0: " + size);
        }
    }
}
