package tungnn.tutor.java.tool.todo;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TodoAppTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-06-10T00:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path vault;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        out.reset();
        err.reset();
        return TodoApp.run(
                args,
                Map.of("TODO_VAULT_DIR", vault.toString()),
                CLOCK,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    @Test
    void shouldAddListAndCompleteATask() throws IOException {
        assertThat(run("add", "Buy", "milk", "--due", "2026-06-11", "--tag", "home"))
                .isZero();
        assertThat(run("list", "--tag", "home")).isZero();
        var id = out.toString(StandardCharsets.UTF_8).split(" ", 2)[0];

        assertThat(run("done", id)).isZero();

        assertThat(Files.readString(vault.resolve("Inbox.md"))).contains("- [x] Buy milk", "✅ 2026-06-10");
    }

    @Test
    void shouldExitWithTwoOnAUsageError() {
        assertThat(run("nope")).isEqualTo(2);
        assertThat(run("list", "--due-before", "tomorrow")).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("Invalid date for --due-before", "Usage:");
    }

    @Test
    void shouldRejectAnOptionOfAnotherCommand() {
        assertThat(run("done", "1", "--text", "x")).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("Unknown option: --text", "Usage:");
    }
}
