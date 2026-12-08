package tungnn.tutor.java.core.lib.stream;

import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Gatherer;
import java.util.stream.Gatherers;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public final class StreamUtils {

    private static final Object NULL_KEY = new Object();

    private StreamUtils() {}

    public static <T> Stream<T> stream(Iterable<T> iterable) {
        Objects.requireNonNull(iterable, "iterable must not be null");
        return StreamSupport.stream(iterable.spliterator(), false);
    }

    public static <T> Stream<T> stream(Iterator<T> iterator) {
        Objects.requireNonNull(iterator, "iterator must not be null");
        return StreamSupport.stream(Spliterators.spliteratorUnknownSize(iterator, Spliterator.ORDERED), false);
    }

    public static <T> Stream<T> ofNullable(Collection<T> collection) {
        return collection == null ? Stream.empty() : collection.stream();
    }

    public static <A, B, R> Stream<R> zip(
            List<A> first, List<B> second, BiFunction<? super A, ? super B, ? extends R> zipper) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        Objects.requireNonNull(zipper, "zipper must not be null");
        return IntStream.range(0, Math.min(first.size(), second.size()))
                .mapToObj(i -> zipper.apply(first.get(i), second.get(i)));
    }

    public static <T> Stream<Indexed<T>> withIndex(Stream<T> stream) {
        Objects.requireNonNull(stream, "stream must not be null");
        return stream.gather(Gatherer.<T, int[], Indexed<T>>ofSequential(
                () -> new int[1],
                (index, item, downstream) -> downstream.push(new Indexed<>(index[0]++, item))));
    }

    public static <T> Predicate<T> distinctBy(Function<? super T, ?> keyFn) {
        Objects.requireNonNull(keyFn, "keyFn must not be null");
        var seen = ConcurrentHashMap.newKeySet();
        return item -> {
            Object key = keyFn.apply(item);
            return seen.add(key != null ? key : NULL_KEY);
        };
    }

    public static <T> Stream<List<T>> batch(Stream<T> stream, int size) {
        Objects.requireNonNull(stream, "stream must not be null");
        return stream.gather(Gatherers.windowFixed(size));
    }

    public static <T> Stream<T> takeUntil(Stream<T> stream, Predicate<? super T> stop) {
        Objects.requireNonNull(stream, "stream must not be null");
        Objects.requireNonNull(stop, "stop must not be null");
        // Unlike takeWhile, the element that matches is emitted before the stream is cut
        return stream.gather(Gatherer.<T, T>ofSequential(
                (_, item, downstream) -> downstream.push(item) && !stop.test(item)));
    }

    @SafeVarargs
    public static <T> Stream<T> concat(Stream<? extends T>... streams) {
        Objects.requireNonNull(streams, "streams must not be null");
        return Arrays.stream(streams).flatMap(Function.identity());
    }

    public record Indexed<T>(int index, T value) {}
}
