package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class QueryOptionsTest {

    @Test
    void roundsTheTimeoutUpToWholeSeconds() {
        assertThat(QueryOptions.DEFAULT.queryTimeoutSeconds()).isZero();
        assertThat(timeout(Duration.ZERO).queryTimeoutSeconds()).isZero();
        assertThat(timeout(Duration.ofNanos(1)).queryTimeoutSeconds()).isEqualTo(1);
        assertThat(timeout(Duration.ofMillis(1500)).queryTimeoutSeconds()).isEqualTo(2);
        assertThat(timeout(Duration.ofSeconds(3)).queryTimeoutSeconds()).isEqualTo(3);
        assertThat(timeout(Duration.ofSeconds(Integer.MAX_VALUE)).queryTimeoutSeconds())
                .isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void rejectsInvalidValues() {
        assertThatThrownBy(() -> QueryOptions.DEFAULT.withFetchSize(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> timeout(Duration.ofMillis(-1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> timeout(Duration.ofSeconds(Integer.MAX_VALUE, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> timeout(Duration.ofSeconds(Long.MAX_VALUE, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static QueryOptions timeout(Duration duration) {
        return QueryOptions.DEFAULT.withQueryTimeout(duration);
    }
}
