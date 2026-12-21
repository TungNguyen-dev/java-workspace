package tungnn.tutor.java.core.lib.lang;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ObjectUtilsTest {

    @Test
    void picksDefaultsAndFirstNonNull() {
        assertThat(ObjectUtils.defaultIfNull(null, "b")).isEqualTo("b");
        assertThat(ObjectUtils.defaultIfNull("a", "b")).isEqualTo("a");
        assertThat(ObjectUtils.firstNonNull(null, "x", "y")).contains("x");
        assertThat(ObjectUtils.firstNonNull((String) null)).isEmpty();
        assertThat(ObjectUtils.allNull(null, null)).isTrue();
        assertThat(ObjectUtils.anyNull("a", null)).isTrue();
    }

    @Test
    void detectsEmptyValues() {
        assertThat(List.of("", List.of(), Map.of(), Optional.empty(), new int[0], new String[0]))
                .allMatch(ObjectUtils::isEmpty);
        assertThat(ObjectUtils.isEmpty(null)).isTrue();
        assertThat(ObjectUtils.isEmpty(new int[] {1})).isFalse();
        assertThat(ObjectUtils.isEmpty(0)).isFalse();
    }

    @Test
    void validatesArguments() {
        assertThatThrownBy(() -> ObjectUtils.requireNonBlank(" ", "name"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("name must not be blank");
        assertThatThrownBy(() -> ObjectUtils.requireNonEmpty(List.of(), "items"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ObjectUtils.requireNonEmpty(null, "items"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ObjectUtils.requireInRange(11, 1, 10, "size"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(ObjectUtils.requireInRange(10, 1, 10, "size")).isEqualTo(10);
        assertThatThrownBy(() -> ObjectUtils.requireTrue(false, "nope")).hasMessage("nope");
    }
}
