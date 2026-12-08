package tungnn.tutor.java.core.lib.collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class MapUtilsTest {

    private final Map<String, Integer> scores = Map.of("a", 3, "b", 1, "c", 2);

    @Test
    void handlesEmptyAndDefaults() {
        assertThat(MapUtils.isEmpty(null)).isTrue();
        assertThat(MapUtils.nullToEmpty(null)).isEmpty();
        assertThat(MapUtils.getOrDefault(null, "a", 9)).isEqualTo(9);
        assertThat(MapUtils.getOrDefault(scores, "z", 9)).isEqualTo(9);
        assertThat(MapUtils.getOrDefault(scores, "a", 9)).isEqualTo(3);
    }

    @Test
    void transformsMaps() {
        assertThat(MapUtils.invert(scores)).containsEntry(3, "a");
        assertThatThrownBy(() -> MapUtils.invert(Map.of("a", 1, "b", 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(MapUtils.filterKeys(scores, "a"::equals)).containsOnlyKeys("a");
        assertThat(MapUtils.filterValues(scores, v -> v > 1)).containsOnlyKeys("a", "c");
        assertThat(MapUtils.mapValues(scores, v -> v * 10)).containsEntry("b", 10);
        assertThat(MapUtils.sortByValue(scores).keySet()).containsExactly("b", "c", "a");
    }

    @Test
    void mergesWithResolver() {
        assertThat(MapUtils.merge(scores, Map.of("a", 4, "d", 5), Integer::sum))
                .containsEntry("a", 7)
                .containsEntry("d", 5)
                .hasSize(4);
    }
}
