package tungnn.tutor.java.foundation.stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class StreamUtilsTest {

    @Test
    void createsStreams() {
        Iterable<Integer> iterable = List.of(1, 2);

        assertThat(StreamUtils.stream(iterable)).containsExactly(1, 2);
        assertThat(StreamUtils.stream(List.of(3).iterator())).containsExactly(3);
        assertThat(StreamUtils.ofNullable(null)).isEmpty();
        assertThat(StreamUtils.concat(Stream.of(1), Stream.of(2), Stream.of(3))).containsExactly(1, 2, 3);
    }

    @Test
    void zipsAndIndexes() {
        assertThat(StreamUtils.zip(List.of("a", "b"), List.of(1), (s, i) -> s + i))
                .containsExactly("a1");
        assertThat(StreamUtils.withIndex(Stream.of("x", "y")))
                .containsExactly(new StreamUtils.Indexed<>(0, "x"), new StreamUtils.Indexed<>(1, "y"));
    }

    @Test
    void filtersAndBatches() {
        assertThat(Arrays.asList("a", null, "b", null).stream()
                        .filter(StreamUtils.distinctBy(s -> s == null ? null : s.length())))
                .containsExactly("a", null);
        assertThat(StreamUtils.batch(Stream.of(1, 2, 3), 2)).containsExactly(List.of(1, 2), List.of(3));
        assertThatThrownBy(() -> StreamUtils.batch(Stream.of(1), 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(StreamUtils.takeUntil(Stream.iterate(1, i -> i + 1), i -> i == 3))
                .containsExactly(1, 2, 3);
    }
}
