package tungnn.tutor.java.foundation.collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ChunkUtilsTest {

    @Test
    void chunksListsKeepingOrderAndNulls() {
        assertThat(ChunkUtils.chunkList(Arrays.asList(1, null, 3, 4, 5), 2))
                .containsExactly(Arrays.asList(1, null), Arrays.asList(3, 4), List.of(5));
        assertThat(ChunkUtils.chunkList(List.of(1, 2), 2)).containsExactly(List.of(1, 2));
        assertThat(ChunkUtils.chunkList(List.of(1, 2), Integer.MAX_VALUE)).containsExactly(List.of(1, 2));
        assertThat(ChunkUtils.chunkList(List.of(), 2)).isEmpty();
    }

    @Test
    void chunksAnyCollection() {
        var queue = new ArrayDeque<>(List.of(1, 2, 3));

        assertThat(ChunkUtils.chunkCollection(queue, 2)).containsExactly(List.of(1, 2), List.of(3));
        assertThat(ChunkUtils.chunkCollectionAsStream(queue, 2)).containsExactly(List.of(1, 2), List.of(3));
    }

    @Test
    void chunksStreamsIntoAList() {
        assertThat(ChunkUtils.chunkStream(Stream.of(1, null, 3), 2))
                .containsExactly(Arrays.asList(1, null), List.of(3));
        assertThatThrownBy(() -> ChunkUtils.chunkStream(Stream.of(1), 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chunksSetsInIterationOrder() {
        var chunks = ChunkUtils.chunkSet(new LinkedHashSet<>(List.of("c", "a", "b")), 2);

        assertThat(chunks).hasSize(2);
        assertThat(chunks.getFirst()).containsExactly("c", "a");
        assertThat(chunks.getLast()).containsExactly("b");
    }

    @Test
    void chunksMapsKeepingOrderAndNullValues() {
        var map = new LinkedHashMap<String, Integer>();
        map.put("c", 3);
        map.put("a", null);
        map.put("b", 2);

        var chunks = ChunkUtils.chunkMap(map, 2);

        assertThat(chunks).hasSize(2);
        assertThat(chunks.getFirst().keySet()).containsExactly("c", "a");
        assertThat(chunks.getFirst()).containsEntry("a", null);
        assertThat(chunks.getLast()).containsExactly(Map.entry("b", 2));
    }

    @Test
    void returnsUnmodifiableChunks() {
        var list = ChunkUtils.chunkList(List.of(1), 1).getFirst();
        var set = ChunkUtils.chunkSet(Set.of(1), 1).getFirst();
        var map = ChunkUtils.chunkMap(Map.of(1, 1), 1).getFirst();

        assertThatThrownBy(() -> list.add(2)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> set.add(2)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> map.put(2, 2)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void readsTheSourceOnlyWhenTheStreamIsConsumed() {
        var source = new ArrayList<>(List.of(1));
        var chunks = ChunkUtils.<Integer>chunkListAsStream(source, 3);
        source.addAll(List.of(2, 3));

        assertThat(chunks).containsExactly(List.of(1, 2, 3));
    }

    @Test
    void chunksStreamsLazilyAndKeepsCloseHandlers() {
        var closed = new AtomicBoolean();

        try (var chunks =
                ChunkUtils.chunkStreamAsStream(Stream.iterate(1, i -> i + 1).onClose(() -> closed.set(true)), 2)) {
            assertThat(chunks.limit(2)).containsExactly(List.of(1, 2), List.of(3, 4));
        }

        assertThat(closed).isTrue();
    }

    @Test
    void rejectsInvalidArguments() {
        assertThatThrownBy(() -> ChunkUtils.chunkList(null, 1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ChunkUtils.chunkSet(null, 1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ChunkUtils.chunkMap(null, 1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ChunkUtils.chunkStreamAsStream(null, 1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ChunkUtils.chunkList(List.of(1), 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ChunkUtils.chunkMapAsStream(Map.of(), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
