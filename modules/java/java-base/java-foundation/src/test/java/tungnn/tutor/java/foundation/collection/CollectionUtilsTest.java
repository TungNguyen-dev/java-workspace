package tungnn.tutor.java.foundation.collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CollectionUtilsTest {

    @Test
    void handlesEmptyValues() {
        assertThat(CollectionUtils.isEmpty(null)).isTrue();
        assertThat(CollectionUtils.isNotEmpty(List.of(1))).isTrue();
        assertThat(CollectionUtils.nullToEmpty((List<String>) null)).isEmpty();
        assertThat(CollectionUtils.nullToEmpty((Set<String>) null)).isEmpty();
        assertThat(CollectionUtils.first(List.of())).isEmpty();
        assertThat(CollectionUtils.first(List.of(1, 2))).contains(1);
        assertThat(CollectionUtils.last(List.of(1, 2))).contains(2);
    }

    @Test
    void chunksLists() {
        assertThat(CollectionUtils.chunk(List.of(1, 2, 3, 4, 5), 2))
                .containsExactly(List.of(1, 2), List.of(3, 4), List.of(5));
        assertThat(CollectionUtils.chunk(List.of(1, 2), Integer.MAX_VALUE)).containsExactly(List.of(1, 2));
        assertThat(CollectionUtils.chunk(List.of(), 2)).isEmpty();
        assertThatThrownBy(() -> CollectionUtils.chunk(List.of(1), 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void groupsAndDeduplicates() {
        var words = List.of("a", "bb", "cc", "d");

        assertThat(CollectionUtils.groupBy(words, String::length).get(2)).containsExactly("bb", "cc");
        assertThat(CollectionUtils.partition(words, w -> w.length() > 5))
                .containsEntry(true, List.of())
                .containsEntry(false, words);
        assertThat(CollectionUtils.distinctBy(words, String::length)).containsExactly("a", "bb");
        assertThat(CollectionUtils.distinctBy(Arrays.asList("a", null, null), w -> w))
                .containsExactly("a", null);
    }

    @Test
    void buildsMapsAndRejectsDuplicates() {
        assertThat(CollectionUtils.toMap(List.of("bb", "a"), String::length).keySet())
                .containsExactly(2, 1);
        assertThatThrownBy(() -> CollectionUtils.toMap(List.of("a", "b"), String::length))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Duplicate key: 1");
    }

    @Test
    void combinesCollections() {
        var first = List.of(1, 2, 3);
        var second = List.of(3, 4);

        assertThat(CollectionUtils.union(first, second)).containsExactly(1, 2, 3, 4);
        assertThat(CollectionUtils.intersection(first, second)).containsExactly(3);
        assertThat(CollectionUtils.difference(first, second)).containsExactly(1, 2);
        assertThat(CollectionUtils.flatten(Arrays.asList(first, null, second))).containsExactly(1, 2, 3, 3, 4);
    }
}
