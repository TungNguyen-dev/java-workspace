package tungnn.tutor.java.ai.usage.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.provider.deepseek.DeepSeekUsageProvider;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.support.Fixtures;
import tungnn.tutor.java.ai.usage.support.StubServer;
import tungnn.tutor.java.ai.usage.support.StubServer.Reply;

class DeepSeekUsageProviderTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void shouldParseBalanceStringsAsDecimals() throws Exception {
        try (var server = StubServer.start(request -> Reply.ok(Fixtures.read("deepseek/balance.json")))) {
            var env = Map.of("DEEPSEEK_API_KEY", "key-1", "DEEPSEEK_BASE_URL", server.baseUrl());
            var ctx = new UsageContext(env::get, UsageContext.DEFAULT_TIMEOUT, CLOCK);

            var snapshot = new DeepSeekUsageProvider().fetch(UsageQuery.lastDays(1, CLOCK), ctx);

            assertThat(server.requests().getFirst().path()).isEqualTo("/user/balance");
            assertThat(server.requests().getFirst().header("Authorization")).isEqualTo("Bearer key-1");
            assertThat(snapshot.balances()).singleElement().satisfies(balance -> {
                assertThat(balance.currency()).isEqualTo("CNY");
                assertThat(balance.total().amount()).isEqualByComparingTo(new BigDecimal("110.00"));
                assertThat(balance.toppedUp().amount()).isEqualByComparingTo(new BigDecimal("100.00"));
                assertThat(balance.available()).isTrue();
            });
        }
    }

    @Test
    void shouldBeUnconfiguredWithoutKey() {
        assertThat(new DeepSeekUsageProvider().isConfigured(UsageContext.of(key -> null)))
                .isFalse();
    }
}
