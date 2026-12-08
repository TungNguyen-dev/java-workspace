package tungnn.tutor.java.ai.usage.provider.deepseek;

import java.util.Map;
import java.util.Set;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.usage.model.Balance;
import tungnn.tutor.java.ai.usage.model.Money;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;
import tungnn.tutor.java.ai.usage.spi.UsageCapability;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.ai.usage.spi.UsageProvider;
import tungnn.tutor.java.ai.usage.util.UsageHttpUtils;

public final class DeepSeekUsageProvider implements UsageProvider {

    public static final String ID = "deepseek";
    static final String BALANCE_PATH = "/user/balance";
    private static final String FALLBACK_BASE_URL = "https://api.deepseek.com";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "DeepSeek";
    }

    @Override
    public Set<UsageCapability> capabilities() {
        return Set.of(UsageCapability.BALANCE);
    }

    @Override
    public String configHint() {
        return "Set " + keyEnv();
    }

    @Override
    public boolean isConfigured(UsageContext ctx) {
        return ctx.value(keyEnv()) != null;
    }

    @Override
    public UsageSnapshot fetch(UsageQuery query, UsageContext ctx) throws UsageException {
        var key = ctx.value(keyEnv());
        if (key == null) {
            throw new UsageException(configHint());
        }
        var base = LlmProvider.DEEPSEEK
                .baseUrlEnv()
                .map(ctx::value)
                .orElse(null);
        var url = UsageHttpUtils.joinUrl(
                base != null ? base : LlmProvider.DEEPSEEK.defaultBaseUrl().orElse(FALLBACK_BASE_URL), BALANCE_PATH);
        var client = UsageHttpUtils.newClient(ctx.timeout());
        var body = UsageHttpUtils.getJson(client, url, Map.of("Authorization", "Bearer " + key), ctx.timeout());

        var snapshot = UsageSnapshot.builder(ID, ctx.clock().instant());
        var available = body.path("is_available").isMissingNode()
                ? null
                : Boolean.valueOf(body.path("is_available").asBoolean());
        for (var info : body.path("balance_infos")) {
            var currency = UsageHttpUtils.text(info, "currency");
            if (currency == null) {
                continue;
            }
            snapshot.balance(new Balance(
                    currency,
                    money(info, "total_balance", currency),
                    money(info, "granted_balance", currency),
                    money(info, "topped_up_balance", currency),
                    available));
        }
        snapshot.warning("DeepSeek API exposes the balance only; see the platform Usage page for daily tokens and cost");
        return snapshot.build();
    }

    private static Money money(tools.jackson.databind.JsonNode info, String field, String currency) {
        var value = UsageHttpUtils.text(info, field);
        return value == null ? null : Money.of(value, currency);
    }

    private static String keyEnv() {
        return LlmProvider.DEEPSEEK.apiKeyEnv().orElse("DEEPSEEK_API_KEY");
    }
}
