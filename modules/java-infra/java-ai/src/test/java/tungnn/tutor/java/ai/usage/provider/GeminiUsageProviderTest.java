package tungnn.tutor.java.ai.usage.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.usage.ProviderResult;
import tungnn.tutor.java.ai.usage.UsageService;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.provider.gemini.GeminiUsageProvider;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.ai.usage.util.UsageHttpUtils;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;
import tungnn.tutor.java.testing.StubServer.Reply;

class GeminiUsageProviderTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T00:00:00Z"), ZoneOffset.UTC);

    private static UsageContext context(String baseUrl, String billingTable) {
        var env = new HashMap<String, String>();
        env.put("GOOGLE_CLOUD_PROJECT", "demo-project");
        env.put(GeminiUsageProvider.ENV_MONITORING_URL, baseUrl);
        env.put(GeminiUsageProvider.ENV_BIGQUERY_URL, baseUrl);
        if (billingTable != null) {
            env.put(GeminiUsageProvider.ENV_BILLING_TABLE, billingTable);
        }
        return new UsageContext(env::get, UsageContext.DEFAULT_TIMEOUT, CLOCK);
    }

    private static Reply route(StubServer.Request request) {
        if (request.path().endsWith("/queries")) {
            return Reply.ok(FixtureUtils.read("gemini/bigquery.json"));
        }
        return Reply.ok(FixtureUtils.read(
                request.query().contains("generate_content_usage_output_token_count")
                        ? "gemini/tokens.json"
                        : "gemini/requests.json"));
    }

    @Test
    void shouldAlignTheMonitoringBucketsToUtcDays() throws Exception {
        var clock = java.time.Clock.fixed(Instant.parse("2026-12-05T15:30:00Z"), java.time.ZoneOffset.UTC);
        try (var server = StubServer.start(GeminiUsageProviderTest::route)) {
            new GeminiUsageProvider(() -> "token-1")
                    .fetch(UsageQuery.lastDays(7, clock), context(server.baseUrl(), null));

            assertThat(server.requests().getFirst().query())
                    .contains("interval.startTime=2026-11-28T00%3A00%3A00Z")
                    .contains("interval.endTime=2026-12-06T00%3A00%3A00Z");
        }
    }

    @Test
    void shouldAlignTheBillingQueryToUtcDays() throws Exception {
        var clock = Clock.fixed(Instant.parse("2026-12-05T15:30:00Z"), ZoneOffset.UTC);
        try (var server = StubServer.start(GeminiUsageProviderTest::route)) {
            new GeminiUsageProvider(() -> "token-1")
                    .fetch(
                            UsageQuery.lastDays(7, clock),
                            context(server.baseUrl(), "demo-project.billing.gcp_billing_export_v1_X"));

            var query = server.requests().stream()
                    .filter(r -> r.path().endsWith("/queries"))
                    .findFirst()
                    .orElseThrow();
            var params = new HashMap<String, String>();
            UsageHttpUtils.MAPPER
                    .readTree(query.body())
                    .path("queryParameters")
                    .forEach(p -> params.put(
                            p.path("name").asText(),
                            p.path("parameterValue").path("value").asText()));
            assertThat(params)
                    .containsEntry("from", "2026-11-28T00:00:00Z")
                    .containsEntry("to", "2026-12-06T00:00:00Z");
        }
    }

    @Test
    void shouldCollectRequestsTokensAndCost() throws Exception {
        try (var server = StubServer.start(GeminiUsageProviderTest::route)) {
            var provider = new GeminiUsageProvider(() -> "token-1");

            var snapshot = provider.fetch(
                    UsageQuery.lastDays(7, CLOCK),
                    context(server.baseUrl(), "demo-project.billing.gcp_billing_export_v1_X"));

            assertThat(snapshot.requests()).hasSize(2);
            assertThat(snapshot.requests().getFirst().count()).isEqualTo(42);
            assertThat(snapshot.requests().get(1).responseCode()).isEqualTo("429");
            assertThat(snapshot.tokens()).singleElement().satisfies(t -> {
                assertThat(t.model()).isEqualTo("gemini-3.8-flash");
                assertThat(t.output()).isEqualTo(9000);
                assertThat(t.day()).isEqualTo(LocalDate.of(2026, 12, 1));
            });
            assertThat(snapshot.costs()).hasSize(2);
            assertThat(snapshot.costs().getFirst().amount().currency()).isEqualTo("USD");
            assertThat(snapshot.warnings()).isEmpty();

            assertThat(server.requests().getFirst().header("Authorization")).isEqualTo("Bearer token-1");
            assertThat(server.requests().getFirst().path()).isEqualTo("/v3/projects/demo-project/timeSeries");
            var query = server.requests().stream()
                    .filter(r -> r.path().endsWith("/queries"))
                    .findFirst()
                    .orElseThrow();
            assertThat(query.method()).isEqualTo("POST");
            assertThat(query.body())
                    .contains("\"useLegacySql\":false")
                    .contains("@service")
                    .contains("Gemini API");
        }
    }

    @Test
    void shouldWarnInsteadOfFailingWhenTokenMetricIsMissingOrBillingTableUnset() throws Exception {
        try (var server =
                StubServer.start(request -> request.query().contains("generate_content_usage_output_token_count")
                        ? new Reply(404, "{\"error\":\"unknown metric\"}")
                        : Reply.ok(FixtureUtils.read("gemini/requests.json")))) {
            var snapshot = new GeminiUsageProvider(() -> "token-1")
                    .fetch(UsageQuery.lastDays(7, CLOCK), context(server.baseUrl(), null));

            assertThat(snapshot.requests()).isNotEmpty();
            assertThat(snapshot.tokens()).isEmpty();
            assertThat(snapshot.costs()).isEmpty();
            assertThat(snapshot.warnings()).hasSize(2);
        }
    }

    @Test
    void shouldKeepRequestsAndTokensWhenTheBillingQueryIsTooSlow() throws Exception {
        try (var server = StubServer.start(request -> {
            if (request.path().endsWith("/queries")) {
                LockSupport.parkNanos(Duration.ofSeconds(6).toNanos());
            }
            return route(request);
        })) {
            var base = context(server.baseUrl(), "demo-project.billing.export");
            var context = new UsageContext(base.lookup(), Duration.ofSeconds(4), CLOCK);

            var report = new UsageService(List.of(new GeminiUsageProvider(() -> "token-1")))
                    .fetch(UsageQuery.lastDays(7, CLOCK), context, Set.of());

            assertThat(report.results()).singleElement().satisfies(result -> {
                assertThat(result.status()).isEqualTo(ProviderResult.Status.OK);
                assertThat(result.snapshot().requests()).isNotEmpty();
                assertThat(result.snapshot().warnings())
                        .singleElement()
                        .asString()
                        .contains("did not finish");
            });
        }
    }

    @Test
    void shouldRejectBillingTableThatIsNotAQualifiedName() throws Exception {
        try (var server = StubServer.start(GeminiUsageProviderTest::route)) {
            var provider = new GeminiUsageProvider(() -> "token-1");

            assertThatThrownBy(() -> provider.fetch(
                            UsageQuery.lastDays(7, CLOCK), context(server.baseUrl(), "x`; DROP TABLE y; --")))
                    .isInstanceOf(UsageException.class)
                    .hasMessageContaining("project.dataset.table");
        }
    }

    @Test
    void shouldExplainMissingCredentials() {
        var provider = new GeminiUsageProvider(() -> {
            throw new IOException("no adc");
        });

        assertThatThrownBy(() -> provider.fetch(UsageQuery.lastDays(1, CLOCK), context("http://127.0.0.1:1", null)))
                .isInstanceOf(UsageException.class)
                .hasMessageContaining("Application Default Credentials");
    }

    @Test
    void shouldBeConfiguredOnlyWithProject() {
        var provider = new GeminiUsageProvider(() -> "t");

        assertThat(provider.isConfigured(UsageContext.of(key -> null))).isFalse();
        assertThat(provider.isConfigured(UsageContext.of(Map.of("GOOGLE_CLOUD_PROJECT", "p")::get)))
                .isTrue();
    }
}
