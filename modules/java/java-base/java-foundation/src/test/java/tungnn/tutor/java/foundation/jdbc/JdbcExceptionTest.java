package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;

class JdbcExceptionTest {

    @Test
    void takesTheStateAndVendorCodeFromASqlCause() {
        var exception = new JdbcException("failed", new SQLException("duplicate", "23505", 7));

        assertThat(exception.sqlState()).isEqualTo("23505");
        assertThat(exception.vendorCode()).isEqualTo(7);
    }

    @Test
    void hasNoStateWithoutASqlCause() {
        for (var exception : new JdbcException[] {
            new JdbcException("failed"), new JdbcException("failed", new IllegalStateException())
        }) {
            assertThat(exception.sqlState()).isNull();
            assertThat(exception.vendorCode()).isZero();
        }
    }
}
