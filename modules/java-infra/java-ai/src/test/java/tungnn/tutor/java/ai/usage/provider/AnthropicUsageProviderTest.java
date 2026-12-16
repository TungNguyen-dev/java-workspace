package tungnn.tutor.java.ai.usage.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.provider.anthropic.AnthropicUsageProvider;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.testing.FixtureUtils;
import tungnn.tutor.java.testing.StubServer;
import tungnn.tutor.java.testing.StubServer.Reply;

class AnthropicUsageProviderTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T00:00:00Z"), ZoneOffset.UTC);

    private static UsageContext context(String baseUrl) {
        var env = Map.of(
                AnthropicUsageProvider.ENV_ADMIN_KEY,
                "sk-ant-admin-test",
                AnthropicUsageProvider.ENV_BASE_URL,
                baseUrl);
        return new UsageContext(env::get, UsageContext.DEFAULT_TIMEOUT, CLOCK);
    }

    @Test
    void shouldParseUsageAcrossPagesAndConvertCentsToDollars() throws Exception {
        try (var server = StubServer.start(request -> {
            if (request.path().equals(AnthropicUsageProvider_USAGE)) {
                return Reply.ok(FixtureUtils.read(
                        request.query().contains("page=page-2")
                                ? "anthropic/usage-page2.json"
                                : "anthropic/usage-page1.json"));
            }
            return Reply.ok(FixtureUtils.read("anthropic/cost.json"));
        })) {
            var snapshot = new AnthropicUsageProvider().fetch(UsageQuery.lastDays(7, CLOCK), context(server.baseUrl()));

            assertThat(snapshot.tokens()).hasSize(2);
            var first = snapshot.tokens().getFirst();
            assertThat(first.model()).isEqualTo("claude-sonnet-5-5");
            assertThat(first.day()).isEqualTo(LocalDate.of(2026, 12, 1));
            assertThat(first.input()).isEqualTo(1000);
            assertThat(first.cacheRead()).isEqualTo(500);
            assertThat(first.cacheWrite()).isEqualTo(100);
            assertThat(first.output()).isEqualTo(250);
            assertThat(snapshot.tokens().get(1).model()).isEqualTo("unknown");

            assertThat(snapshot.costs()).hasSize(2);
            assertThat(snapshot.costs().getFirst().amount().amount()).isEqualByComparingTo(new BigDecimal("1.2345"));
            assertThat(snapshot.costs().getFirst().amount().currency()).isEqualTo("USD");
            assertThat(snapshot.costs().get(1).item()).isEqualTo("web_search");
        }
    }

    @Test
    void shouldSendAdminKeyAndRequestedGrouping() throws Exception {
        try (var server = StubServer.start(request -> Reply.ok("{\"data\":[],\"has_more\":false}"))) {
            new AnthropicUsageProvider().fetch(UsageQuery.lastDays(3, CLOCK), context(server.baseUrl()));

            var usage = server.requests().getFirst();
            assertThat(usage.header("x-api-key")).isEqualTo("sk-ant-admin-test");
            assertThat(usage.header("Authorization")).isNull();
            assertThat(usage.header("anthropic-version")).isNotBlank();
            assertThat(usage.query())
                    .contains("starting_at=2026-12-02T00%3A00%3A00Z")
                    .contains("bucket_width=1d")
                    .contains("group_by%5B%5D=model");
            assertThat(server.requests().get(1).path()).isEqualTo("/v1/organizations/cost_report");
        }
    }

    @Test
    void shouldReportHttpFailureWithStatus() {
        try (var server = StubServer.start(request -> new Reply(401, "{\"error\":\"invalid key\"}"))) {
            assertThatThrownBy(() -> new AnthropicUsageProvider()
                            .fetch(UsageQuery.lastDays(1, CLOCK), context(server.baseUrl())))
                    .isInstanceOf(UsageException.class)
                    .hasMessageContaining("HTTP 401");
        }
    }

    @Test
    void shouldBeUnconfiguredWithoutAdminKey() {
        var ctx = UsageContext.of(key -> null);

        assertThat(new AnthropicUsageProvider().isConfigured(ctx)).isFalse();
    }

    private static final String AnthropicUsageProvider_USAGE = "/v1/organizations/usage_report/messages";
}
