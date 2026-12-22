package tungnn.tutor.java.tool.aiusage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.usage.UsageService;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;
import tungnn.tutor.java.ai.usage.spi.UsageCapability;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.ai.usage.spi.UsageProvider;

class AiUsageAppTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T00:00:00Z"), ZoneOffset.UTC);

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private record Fake(String id, boolean fails) implements UsageProvider {
        @Override
        public String displayName() {
            return id;
        }

        @Override
        public Set<UsageCapability> capabilities() {
            return Set.of();
        }

        @Override
        public String configHint() {
            return "set " + id;
        }

        @Override
        public boolean isConfigured(UsageContext ctx) {
            return true;
        }

        @Override
        public UsageSnapshot fetch(UsageQuery query, UsageContext ctx) throws UsageException {
            if (fails) {
                throw new UsageException("HTTP 500");
            }
            return UsageSnapshot.builder(id, CLOCK.instant())
                    .warning("a, \"b\"")
                    .build();
        }
    }

    private int run(boolean fails, String... args) {
        return AiUsageApp.run(
                args,
                key -> null,
                CLOCK,
                new UsageService(List.of(new Fake("a", fails))),
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    private static String text(ByteArrayOutputStream stream) {
        return stream.toString(StandardCharsets.UTF_8);
    }

    @Test
    void shouldPrintTableAndSummary() {
        assertThat(run(false)).isZero();
        assertThat(text(out)).startsWith("Provider  Status").contains("WARNING", "a: OK");
    }

    @Test
    void shouldKeepCsvOnStdoutAndSummaryOnStderr() {
        assertThat(run(false, "--format", "csv")).isZero();
        assertThat(text(out).lines())
                .containsExactly("Provider,Status,Kind,Item,Day,Value,Unit,Note", "a,OK,WARNING,,,,,\"a, \"\"b\"\"\"");
        assertThat(text(err)).contains("a: OK");
    }

    @Test
    void shouldExitWithOneWhenAProviderFails() {
        assertThat(run(true, "--provider", "a", "--days", "3")).isEqualTo(1);
        assertThat(text(out)).contains("HTTP 500");
    }

    @Test
    void shouldExitWithTwoOnBadArguments() {
        assertThat(run(false, "--provider", "zzz")).isEqualTo(2);
        assertThat(run(false, "--days", "abc")).isEqualTo(2);
        assertThat(run(false, "--days", Integer.toString(UsageQuery.MAX_DAYS + 1)))
                .isEqualTo(2);
        assertThat(run(false, "--format", "xml")).isEqualTo(2);
        assertThat(run(false, "--days")).isEqualTo(2);
        assertThat(run(false, "bogus")).isEqualTo(2);
        assertThat(text(err)).contains("Unknown provider", "Usage:");
    }
}
