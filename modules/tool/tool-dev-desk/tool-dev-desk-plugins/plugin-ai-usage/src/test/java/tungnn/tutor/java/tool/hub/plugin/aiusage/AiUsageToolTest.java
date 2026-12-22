package tungnn.tutor.java.tool.hub.plugin.aiusage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.usage.UsageService;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;
import tungnn.tutor.java.ai.usage.spi.UsageCapability;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.ai.usage.spi.UsageProvider;
import tungnn.tutor.java.tool.aiusage.AiUsageService;
import tungnn.tutor.java.tool.hub.api.ToolException;

class AiUsageToolTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T00:00:00Z"), ZoneOffset.UTC);

    private record Fake(String id, boolean configured, boolean fails) implements UsageProvider {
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
            if (fails) {
                throw new UsageException("HTTP 500");
            }
            return UsageSnapshot.builder(id, CLOCK.instant()).warning("w-" + id).build();
        }
    }

    private static AiUsageTool tool(Fake... providers) {
        return new AiUsageTool(new AiUsageService(new UsageService(List.of(providers))), key -> null, CLOCK);
    }

    @Test
    void shouldOfferEveryLoadedProviderPlusAll() {
        var params =
                tool(new Fake("a", true, false), new Fake("b", true, false)).params();

        assertThat(params.getFirst().type()).isEqualTo("enum:all|a|b");
        assertThat(params.get(1).defaultValue()).isEqualTo("7");
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnRowsForAllProvidersByDefault() throws Exception {
        var result =
                tool(new Fake("a", true, false), new Fake("b", false, false)).execute(null, Map.of());

        assertThat(result.success()).isTrue();
        assertThat(result.incomplete()).isFalse();
        var rows = (List<Map<String, Object>>) result.data();
        assertThat(rows).extracting(r -> r.get("Status")).containsExactly("OK", "NOT_CONFIGURED");
        assertThat(result.message()).isEqualTo("a: OK; b: NOT_CONFIGURED");
    }

    @Test
    void shouldMarkResultIncompleteWhenAProviderFails() throws Exception {
        var result = tool(new Fake("a", true, true)).execute(null, Map.of("provider", "a", "days", "3"));

        assertThat(result.success()).isTrue();
        assertThat(result.incomplete()).isTrue();
    }

    @Test
    void shouldRejectUnknownProviderAndBadDays() {
        var tool = tool(new Fake("a", true, false));

        assertThatThrownBy(() -> tool.execute(null, Map.of("provider", "zzz")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Unknown provider");
        assertThatThrownBy(() -> tool.execute(null, Map.of("days", "abc"))).isInstanceOf(ToolException.class);
        assertThatThrownBy(() -> tool.execute(null, Map.of("days", "0"))).isInstanceOf(ToolException.class);
    }
}
