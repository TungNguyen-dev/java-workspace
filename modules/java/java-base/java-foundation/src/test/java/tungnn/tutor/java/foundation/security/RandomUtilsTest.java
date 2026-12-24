package tungnn.tutor.java.foundation.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RandomUtilsTest {

    @Test
    void generatesRandomValues() {
        assertThat(RandomUtils.randomBytes(16)).hasSize(16);
        assertThat(RandomUtils.randomAlphanumeric(32)).matches("[A-Za-z0-9]{32}");
        assertThat(RandomUtils.randomToken(32)).matches("[A-Za-z0-9_-]{43}");
        // The upper bound is exclusive, so a range of width one has a single outcome
        assertThat(RandomUtils.randomInt(5, 6)).isEqualTo(5);
        assertThatThrownBy(() -> RandomUtils.randomBytes(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generatesUuids() {
        assertThat(RandomUtils.uuid()).hasSize(36).isNotEqualTo(RandomUtils.uuid());
        assertThat(RandomUtils.uuidWithoutDashes()).matches("[0-9a-f]{32}");
        assertThat(RandomUtils.nameUuid("a")).isEqualTo(RandomUtils.nameUuid("a"));
    }
}
