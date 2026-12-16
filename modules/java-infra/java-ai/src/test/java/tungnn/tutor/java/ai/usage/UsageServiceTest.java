package tungnn.tutor.java.ai.usage;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.usage.ProviderResult.Status;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;
import tungnn.tutor.java.ai.usage.spi.UsageCapability;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.ai.usage.spi.UsageProvider;

class UsageServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T00:00:00Z"), ZoneOffset.UTC);

    private interface Action {
        UsageSnapshot run() throws Exception;
    }

    private record Fake(String id, boolean configured, Action action) implements UsageProvider {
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
            return configured;
        }

        @Override
        public UsageSnapshot fetch(UsageQuery query, UsageContext ctx) throws UsageException {
            try {
                return action.run();
            } catch (UsageException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    private static UsageSnapshot empty(String id) {
        return UsageSnapshot.builder(id, CLOCK.instant()).build();
    }

    private static UsageContext context(Duration timeout) {
        return new UsageContext(key -> null, timeout, CLOCK);
    }

    @Test
    void shouldIsolateFailuresAndReportEachStatus() {
        var service = new UsageService(List.of(
                new Fake("c-ok", true, () -> empty("c-ok")),
                new Fake("a-down", true, () -> {
                    throw new UsageException("HTTP 500");
                }),
                new Fake("b-off", false, () -> empty("b-off"))));

        var report = service.fetch(UsageQuery.lastDays(1, CLOCK), context(Duration.ofSeconds(5)), Set.of());

        assertThat(report.results()).extracting(ProviderResult::providerId).containsExactly("a-down", "b-off", "c-ok");
        assertThat(report.results())
                .extracting(ProviderResult::status)
                .containsExactly(Status.ERROR, Status.NOT_CONFIGURED, Status.OK);
        assertThat(report.results().getFirst().error()).isEqualTo("HTTP 500");
        assertThat(report.results().get(1).error()).isEqualTo("set b-off");
        assertThat(report.hasErrors()).isTrue();
    }

    @Test
    void shouldFilterByProviderId() {
        var service = new UsageService(
                List.of(new Fake("one", true, () -> empty("one")), new Fake("two", true, () -> empty("two"))));

        var report = service.fetch(UsageQuery.lastDays(1, CLOCK), context(Duration.ofSeconds(5)), Set.of("TWO"));

        assertThat(report.results()).extracting(ProviderResult::providerId).containsExactly("two");
    }

    @Test
    void shouldReportUnknownProviderIds() {
        var service = new UsageService(List.of(new Fake("one", true, () -> empty("one"))));

        var report =
                service.fetch(UsageQuery.lastDays(1, CLOCK), context(Duration.ofSeconds(5)), Set.of("ONE", "typo"));

        assertThat(report.results()).extracting(ProviderResult::providerId).containsExactly("one", "typo");
        assertThat(report.results().get(1).status()).isEqualTo(Status.ERROR);
        assertThat(report.results().get(1).error())
                .contains("Unknown provider 'typo'")
                .contains("one");
    }

    @Test
    void shouldTimeOutSlowProviderWithoutBlockingOthers() {
        var service = new UsageService(List.of(
                new Fake("slow", true, () -> {
                    Thread.sleep(5_000);
                    return empty("slow");
                }),
                new Fake("fast", true, () -> empty("fast"))));

        var report = service.fetch(UsageQuery.lastDays(1, CLOCK), context(Duration.ofMillis(300)), Set.of());

        assertThat(report.results()).extracting(ProviderResult::status).containsExactly(Status.OK, Status.ERROR);
        assertThat(report.results().get(1).error()).contains("Timed out");
    }

    @Test
    void shouldDiscoverInstalledProviders() {
        assertThat(UsageService.loadInstalled().providerIds()).containsExactly("anthropic", "deepseek", "gemini");
    }
}
