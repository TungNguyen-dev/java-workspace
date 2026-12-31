package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import org.junit.jupiter.api.Test;

class ConnectionUtilsTest {

    @Test
    void failureDoesNotRevealThePassword() {
        var config = new ConnectionUtils.ConnectionConfig(
                "jdbc:nosuch://u:secret@h/db?password=secret", "u", "secret", null);

        var failure = catchThrowableOfType(JdbcException.class, () -> ConnectionUtils.open(config));

        assertThat(failure)
                .hasMessageStartingWith("Cannot connect to jdbc:nosuch://u:***@h/db?password=***: ")
                .hasMessageNotContaining("secret");
        assertThat(failure.getCause()).hasMessageNotContaining("secret");
        assertThat(failure.sqlState()).isEqualTo("08001");
    }
}
