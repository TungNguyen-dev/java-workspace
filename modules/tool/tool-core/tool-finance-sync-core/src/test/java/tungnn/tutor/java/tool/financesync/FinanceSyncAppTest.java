package tungnn.tutor.java.tool.financesync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class FinanceSyncAppTest {

    private static FinanceSyncApp.Options parse(String... args) {
        return FinanceSyncApp.parse(args);
    }

    @Test
    void shouldCollectRepeatedSources() {
        var options = parse("sync", "--source", "bank", "--source", "mail", "--source", "bank", "--dry-run");

        assertThat(options.sources()).containsExactlyInAnyOrder("bank", "mail");
        assertThat(options.dryRun()).isTrue();
        assertThat(options.config()).isEqualTo(Path.of("storage/finance/finance-config.json"));
    }

    @Test
    void shouldReadTheNoteDate() {
        var options = parse("note", "--config", "c.json", "--date", "2026-06-10");

        assertThat(options.date()).isEqualTo(LocalDate.of(2026, 6, 10));
        assertThat(options.config()).isEqualTo(Path.of("c.json"));
    }

    @Test
    void shouldRejectAMissingValue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> parse("sync", "--source"))
                .withMessage("Missing value for --source");
    }

    @Test
    void shouldRejectAnUnknownOption() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> parse("sync", "--nope"))
                .withMessage("Unknown option: --nope");
    }

    @Test
    void shouldRejectAnOptionOfAnotherCommand() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> parse("note", "--source", "bank"))
                .withMessage("Unknown option: --source");
    }

    @Test
    void shouldRejectAnInvalidDate() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> parse("note", "--date", "today"))
                .withMessage("Invalid date for --date: today (use yyyy-MM-dd)");
    }
}
