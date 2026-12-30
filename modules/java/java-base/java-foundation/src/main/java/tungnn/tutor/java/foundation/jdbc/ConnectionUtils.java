package tungnn.tutor.java.foundation.jdbc;

import java.io.Console;
import java.sql.Connection;
import java.util.Arrays;
import java.util.Set;
import java.util.function.Function;

public final class ConnectionUtils {

    public static final String USAGE = "--url <jdbc-url> --user <user> [--password <password>]";

    private static final Set<String> OPTIONS = Set.of("--url", "--user", "--password", "--schema");

    private ConnectionUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public record ConnectionConfig(String url, String user, String password, String schema) {

        public ConnectionConfig {
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("Missing required option --url");
            }
            if (user == null || user.isBlank()) {
                throw new IllegalArgumentException("Missing required option --user");
            }
        }

        @Override
        public String toString() {
            return "ConnectionConfig[url=" + url + ", user=" + user + ", password=***, schema=" + schema + "]";
        }
    }

    public static ConnectionConfig parse(String[] args) {
        return parse(args, ConnectionUtils::readPassword);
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
        var config = new ConnectionConfig(url, user, password, schema);
        if (password != null) {
            return config;
        }
        return new ConnectionConfig(url, user, promptPassword(user, passwordPrompt), schema);
    }

    public static Connection open(ConnectionConfig config) {
        return JdbcUtils.getConnection(config.url(), config.user(), config.password());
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
