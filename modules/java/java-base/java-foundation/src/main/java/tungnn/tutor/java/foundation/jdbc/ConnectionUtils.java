package tungnn.tutor.java.foundation.jdbc;

import java.io.Console;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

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

    public static final class ConnectionArgsUtils {

        public static final String USAGE = "--url <jdbc-url> --user <user> [--password <password>]";

        private static final Set<String> OPTIONS = Set.of("--url", "--user", "--password", "--schema");

        private ConnectionArgsUtils() {
            throw new UnsupportedOperationException("Utility class");
        }

        public static ConnectionConfig parse(String[] args) {
            return parse(args, ConnectionArgsUtils::readPassword);
        }

        public static ConnectionConfig parse(String[] args, Function<String, char[]> passwordPrompt) {
            String url = null;
            String user = null;
            String password = null;
            String schema = null;
            for (var i = 0; i < args.length; i += 2) {
                var option = args[i];
                if (!OPTIONS.contains(option)) {
                    throw unknownArgument(option);
                }
                if (i + 1 >= args.length || OPTIONS.contains(args[i + 1])) {
                    throw new IllegalArgumentException("Missing value for " + option);
                }
                var value = args[i + 1];
                switch (option) {
                    case "--url" -> url = value;
                    case "--user" -> user = value;
                    case "--password" -> password = value;
                    default -> schema = value;
                }
            }
            // Validate everything else first, so that nobody types a password for a command that is going to fail
            requireOption("--url", url);
            requireOption("--user", user);
            var config = new ConnectionConfig(url, user, password, schema);
            if (password != null) {
                return config;
            }
            return new ConnectionConfig(url, user, promptPassword(user, passwordPrompt), schema);
        }

        private static void requireOption(String option, String value) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("Missing required option " + option);
            }
        }

        // The argument may be a mistyped or unquoted password, so never echo a value
        private static IllegalArgumentException unknownArgument(String argument) {
            if (!argument.startsWith("-")) {
                return new IllegalArgumentException("Unexpected argument: every value must follow an option");
            }
            var equals = argument.indexOf('=');
            var name = equals < 0 ? argument : argument.substring(0, equals);
            return new IllegalArgumentException("Unknown option: " + name);
        }

        private static String promptPassword(String user, Function<String, char[]> passwordPrompt) {
            var chars = passwordPrompt.apply("Password for " + user + ": ");
            if (chars == null) {
                throw new IllegalStateException("No password was entered: pass --password");
            }
            try {
                return new String(chars);
            } finally {
                Arrays.fill(chars, '\0');
            }
        }

        public static char[] readPassword(String prompt) {
            Console console = System.console();
            // Since JDK 22 a console also exists for redirected input, where typing would not be hidden
            if (console == null || !console.isTerminal()) {
                throw new IllegalStateException("No console to ask for the password: pass --password");
            }
            return console.readPassword("%s", prompt);
        }
    }

    static final class JdbcUrlUtils {

        private static final Pattern PARAMETER = Pattern.compile("(?i)([?&;]\\s*(?:password|pwd)\\s*=)[^&;]*");
        private static final Pattern AUTHORITY = Pattern.compile("(//[^/:@?;]*:)[^@/]*@");
        private static final Pattern ORACLE = Pattern.compile("(?i)(jdbc:oracle:[a-z]+:[^/@:]*/)[^@]*@");

        private JdbcUrlUtils() {
            throw new UnsupportedOperationException("Utility class");
        }

        static String maskPassword(String url) {
            var masked = PARAMETER.matcher(url).replaceAll("$1***");
            masked = AUTHORITY.matcher(masked).replaceAll("$1***@");
            return ORACLE.matcher(masked).replaceAll("$1***@");
        }
    }

    public record ConnectionConfig(String url, String user, String password, String schema) {

        public ConnectionConfig {
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("url must not be blank");
            }
            if (user == null || user.isBlank()) {
                throw new IllegalArgumentException("user must not be blank");
            }
        }

        @Override
        public String toString() {
            return "ConnectionConfig[url=" + JdbcUrlUtils.maskPassword(url) + ", user=" + user + ", password="
                    + (password == null ? null : "***") + ", schema=" + schema + "]";
        }
    }
}
