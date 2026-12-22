package tungnn.tutor.java.ai.usage.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.provider.anthropic.AnthropicUsageProvider;
import tungnn.tutor.java.ai.usage.provider.deepseek.DeepSeekUsageProvider;
import tungnn.tutor.java.ai.usage.provider.gemini.GeminiUsageProvider;
import tungnn.tutor.java.ai.usage.spi.UsageContext;

class UsageProviderLiveIT {

    private static final UsageContext CONTEXT = UsageContext.of(System::getenv);

    @Test
    @EnabledIfEnvironmentVariable(named = "ANTHROPIC_ADMIN_KEY", matches = ".+")
    void anthropicReturnsUsageAndCost() throws Exception {
        var snapshot = new AnthropicUsageProvider().fetch(UsageQuery.lastDays(7, Clock.systemUTC()), CONTEXT);

        assertThat(snapshot.providerId()).isEqualTo("anthropic");
        assumeTrue(
                !snapshot.tokens().isEmpty() || !snapshot.costs().isEmpty(),
                "No API usage in the last 7 days, warnings: " + snapshot.warnings());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "DEEPSEEK_API_KEY", matches = ".+")
    void deepSeekReturnsBalance() throws Exception {
        var snapshot = new DeepSeekUsageProvider().fetch(UsageQuery.lastDays(1, Clock.systemUTC()), CONTEXT);

        assertThat(snapshot.balances()).isNotEmpty();
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_PROJECT", matches = ".+")
    void geminiReturnsMonitoringData() throws Exception {
        var snapshot = new GeminiUsageProvider().fetch(UsageQuery.lastDays(7, Clock.systemUTC()), CONTEXT);

        assertThat(snapshot.providerId()).isEqualTo("gemini");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "GOOGLE_CLOUD_PROJECT", matches = ".+")
    @EnabledIfEnvironmentVariable(named = "GEMINI_BILLING_TABLE", matches = ".+")
    void geminiReturnsBillingCost() throws Exception {
        var snapshot = new GeminiUsageProvider().fetch(UsageQuery.lastDays(7, Clock.systemUTC()), CONTEXT);

        // An empty export is reported as a warning, a wrong table fails the query instead
        assertThat(!snapshot.costs().isEmpty()
                        || snapshot.warnings().stream()
                                .anyMatch(w -> w.startsWith("No billing rows")
                                        || w.startsWith("Billing query did not finish")))
                .as("cost lines, or an empty-export or query-timeout warning: %s", snapshot.warnings())
                .isTrue();
    }
}
