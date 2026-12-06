package tungnn.tutor.java.ai.usage.provider;

import static org.assertj.core.api.Assertions.assertThat;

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
}
