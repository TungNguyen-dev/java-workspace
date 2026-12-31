package tungnn.tutor.java.foundation.jdbc;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;

public final class ConnectionUtils {

    private ConnectionUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static Connection open(ConnectionConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        try {
            return DriverManager.getConnection(config.url(), config.user(), config.password());
        } catch (SQLException e) {
            throw failure(config, e);
        }
    }

    private static JdbcException failure(ConnectionConfig config, SQLException e) {
        var message = sanitize(config, e.getMessage());
        var cause = e;
        // Drivers may repeat the URL or the password, and the cause is printed with the stack trace
        if (!Objects.equals(message, e.getMessage())) {
            cause = new SQLException(message, e.getSQLState(), e.getErrorCode());
            cause.setStackTrace(e.getStackTrace());
        }
        return new JdbcException(
                "Cannot connect to " + JdbcUrlUtils.maskPassword(config.url()) + ": " + message, cause);
    }

    private static String sanitize(ConnectionConfig config, String message) {
        if (message == null) {
            return null;
        }
        // The whole URL goes first, because DriverManager repeats it verbatim
        var sanitized =
                JdbcUrlUtils.maskPassword(message.replace(config.url(), JdbcUrlUtils.maskPassword(config.url())));
        var password = config.password();
        return password == null || password.isEmpty() ? sanitized : sanitized.replace(password, "***");
    }
}
