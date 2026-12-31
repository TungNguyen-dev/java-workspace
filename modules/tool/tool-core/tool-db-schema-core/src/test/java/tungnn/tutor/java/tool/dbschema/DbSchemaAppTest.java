package tungnn.tutor.java.tool.dbschema;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.foundation.jdbc.ConnectionUtils;
import tungnn.tutor.java.foundation.jdbc.JdbcException;

class DbSchemaAppTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();
    private final List<ConnectionUtils.ConnectionConfig> opened = new ArrayList<>();
    private final List<String> prompts = new ArrayList<>();

    private final Function<String, char[]> prompt = text -> {
        prompts.add(text);
        return "typed-secret".toCharArray();
    };

    @Test
    void noArgumentsPrintUsage() {
        assertThat(run(prompt)).isEqualTo(2);
        assertThat(err.toString()).contains("--url", "Usage:");
        assertThat(opened).isEmpty();
    }

    @Test
    void unknownOptionIsAUsageError() {
        assertThat(run(prompt, "--port", "1")).isEqualTo(2);
        assertThat(err.toString()).contains("Unknown option: --port", "Usage:");
    }

    @Test
    void optionWithoutValueIsAUsageError() {
        assertThat(run(prompt, "--url")).isEqualTo(2);
        assertThat(err.toString()).contains("Missing value for --url", "Usage:");
    }

    @Test
    void passesEveryOptionToTheOpenerAndReportsItsFailure() {
        var code = run(prompt, "--url", "jdbc:x", "--user", "u", "--password", "secret", "--schema", "s");

        assertThat(code).isEqualTo(1);
        assertThat(opened).containsExactly(new ConnectionUtils.ConnectionConfig("jdbc:x", "u", "secret", "s"));
        assertThat(prompts).isEmpty();
        assertThat(err.toString()).contains("connection refused").doesNotContain("Usage:");
        assertThat(out.toString() + err).doesNotContain("secret");
    }

    @Test
    void promptsOnceForAMissingPassword() {
        assertThat(run(prompt, "--url", "jdbc:x", "--user", "u")).isEqualTo(1);
        assertThat(prompts).hasSize(1);
        assertThat(opened).containsExactly(new ConnectionUtils.ConnectionConfig("jdbc:x", "u", "typed-secret", null));
        assertThat(out.toString() + err).doesNotContain("typed-secret");
    }

    @Test
    void promptWithoutConsoleIsAUsageError() {
        Function<String, char[]> noConsole = text -> {
            throw new IllegalStateException("No console to ask for the password: pass --password");
        };

        assertThat(run(noConsole, "--url", "jdbc:x", "--user", "u")).isEqualTo(2);
        assertThat(err.toString()).contains("--password", "Usage:");
        assertThat(opened).isEmpty();
    }

    @Test
    void helpPrintsUsageToStandardOutput() {
        assertThat(run(prompt, "--help")).isZero();
        assertThat(run(prompt, "-h")).isZero();
        assertThat(out.toString()).contains("Usage:", "--schema");
        assertThat(err.toString()).isEmpty();
    }

    private int run(Function<String, char[]> passwordPrompt, String... args) {
        Function<ConnectionUtils.ConnectionConfig, Connection> opener = config -> {
            opened.add(config);
            throw new JdbcException("connection refused", null);
        };
        return DbSchemaApp.run(args, opener, passwordPrompt, new PrintStream(out), new PrintStream(err));
    }
}
