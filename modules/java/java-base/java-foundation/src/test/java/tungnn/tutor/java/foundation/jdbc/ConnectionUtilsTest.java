package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.foundation.jdbc.ConnectionUtils.ConnectionConfig;

class ConnectionUtilsTest {

    private static final Function<String, char[]> NO_PROMPT = prompt -> {
        throw new AssertionError("the password prompt must not be called");
    };

    @Test
    void parsesEveryOptionWithoutPrompting() {
        var config = parse("--url", "jdbc:x", "--user", "u", "--password", "p", "--schema", "s");

        assertThat(config).isEqualTo(new ConnectionConfig("jdbc:x", "u", "p", "s"));
    }

    @Test
    void schemaIsOptional() {
        assertThat(parse("--url", "jdbc:x", "--user", "u", "--password", "p").schema())
                .isNull();
    }

    @Test
    void urlAndUserAreRequired() {
        assertThatThrownBy(() -> parse("--user", "u"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("--url");
        assertThatThrownBy(() -> parse("--url", "jdbc:x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("--user");
    }

    @Test
    void rejectsAMissingValue() {
        assertThatThrownBy(() -> parse("--url"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --url");
        assertThatThrownBy(() -> parse("--url", "--user", "u"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing value for --url");
    }

    @Test
    void rejectsUnknownArgumentsWithoutEchoingValues() {
        assertThatThrownBy(() -> parse("--port", "1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown option: --port");
        assertThatThrownBy(() -> parse("--pasword=secret"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown option: --pasword");
        assertThatThrownBy(() -> parse("--password", "my", "secret"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining("secret");
    }

    @Test
    void takesThePasswordFromThePromptAndClearsIt() {
        var typed = "secret".toCharArray();
        var prompts = new ArrayList<String>();

        var config = ConnectionUtils.parse(new String[] {"--url", "jdbc:x", "--user", "u"}, prompt -> {
            prompts.add(prompt);
            return typed;
        });

        assertThat(config.password()).isEqualTo("secret");
        assertThat(prompts).containsExactly("Password for u: ");
        assertThat(typed).containsOnly('\0');
    }

    @Test
    void failsWhenThePromptReturnsNothing() {
        assertThatThrownBy(() -> ConnectionUtils.parse(new String[] {"--url", "jdbc:x", "--user", "u"}, prompt -> null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("--password");
    }

    @Test
    void toStringHidesThePassword() {
        assertThat(new ConnectionConfig("jdbc:x", "u", "secret", null).toString())
                .contains("jdbc:x", "password=***")
                .doesNotContain("secret");
    }

    private static ConnectionConfig parse(String... args) {
        return ConnectionUtils.parse(args, NO_PROMPT);
    }
}
