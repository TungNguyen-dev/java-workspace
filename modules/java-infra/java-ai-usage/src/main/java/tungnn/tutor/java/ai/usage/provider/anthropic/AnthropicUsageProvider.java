package tungnn.tutor.java.ai.usage.provider.anthropic;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tungnn.tutor.java.ai.usage.model.CostLine;
import tungnn.tutor.java.ai.usage.model.Money;
import tungnn.tutor.java.ai.usage.model.TokenUsage;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;
import tungnn.tutor.java.ai.usage.spi.UsageCapability;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.ai.usage.spi.UsageProvider;
import tungnn.tutor.java.ai.usage.util.UsageHttpUtils;

public final class AnthropicUsageProvider implements UsageProvider {

    public static final String ID = "anthropic";
    public static final String ENV_ADMIN_KEY = "ANTHROPIC_ADMIN_KEY";
    public static final String ENV_BASE_URL = "ANTHROPIC_ADMIN_BASE_URL";
    public static final String DEFAULT_BASE_URL = "https://api.anthropic.com";

    static final String USAGE_PATH = "/v1/organizations/usage_report/messages";
    static final String COST_PATH = "/v1/organizations/cost_report";

    private static final String API_VERSION = "2023-06-01";
    private static final int PAGE_LIMIT = 31;
    private static final int MAX_PAGES = 50;
    private static final int CENTS_SCALE = 2;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Anthropic";
    }

    @Override
    public Set<UsageCapability> capabilities() {
        return Set.of(UsageCapability.TOKENS, UsageCapability.COST);
    }

    @Override
    public String configHint() {
        return "Set " + ENV_ADMIN_KEY + " (an Admin API key, sk-ant-admin..., not the regular ANTHROPIC_API_KEY)";
    }

    @Override
    public boolean isConfigured(UsageContext ctx) {
        return ctx.value(ENV_ADMIN_KEY) != null;
    }

    @Override
    public UsageSnapshot fetch(UsageQuery query, UsageContext ctx) throws UsageException {
        var key = ctx.value(ENV_ADMIN_KEY);
        if (key == null) {
            throw new UsageException(configHint());
        }
        var base = ctx.value(ENV_BASE_URL, DEFAULT_BASE_URL);
        var client = UsageHttpUtils.newClient(ctx.timeout());
        var headers = headers(key);
        var snapshot = UsageSnapshot.builder(ID, ctx.clock().instant());

        var usageQuery = UsageHttpUtils.query(
                "starting_at", query.from().toString(),
                "ending_at", query.to().toString(),
                "bucket_width", "1d",
                "limit", Integer.toString(PAGE_LIMIT));
        var usageGroup = UsageHttpUtils.query("group_by[]", "model");
        for (var page : pages(client, base + USAGE_PATH, usageQuery + "&" + usageGroup, headers, ctx)) {
            readUsage(page, snapshot);
        }

        var costQuery = UsageHttpUtils.query(
                "starting_at", query.from().toString(),
                "ending_at", query.to().toString(),
                "bucket_width", "1d",
                "limit", Integer.toString(PAGE_LIMIT));
        var costGroup = UsageHttpUtils.query("group_by[]", "description");
        for (var page : pages(client, base + COST_PATH, costQuery + "&" + costGroup, headers, ctx)) {
            readCost(page, snapshot);
        }
        return snapshot.build();
    }

    private static Map<String, String> headers(String key) {
        // Both forms are sent because the Admin API docs have shown each of them
        var headers = new LinkedHashMap<String, String>();
        headers.put("x-api-key", key);
        headers.put("Authorization", "Bearer " + key);
        headers.put("anthropic-version", API_VERSION);
        return headers;
    }

    private static java.util.List<JsonNode> pages(
            HttpClient client, String url, String query, Map<String, String> headers, UsageContext ctx)
            throws UsageException {
        var pages = new java.util.ArrayList<JsonNode>();
        String next = null;
        for (int i = 0; i < MAX_PAGES; i++) {
            var full = url + "?" + query + (next == null ? "" : "&" + UsageHttpUtils.query("page", next));
            var page = UsageHttpUtils.getJson(client, full, headers, ctx.timeout());
            pages.add(page);
            next = UsageHttpUtils.text(page, "next_page");
            if (!page.path("has_more").asBoolean(false) || next == null) {
                return pages;
            }
        }
        throw new UsageException("Anthropic report exceeds " + MAX_PAGES + " pages, use a shorter range");
    }

    private static void readUsage(JsonNode page, UsageSnapshot.Builder snapshot) {
        for (var bucket : page.path("data")) {
            var day = UsageHttpUtils.dayOf(UsageHttpUtils.text(bucket, "starting_at"));
            for (var result : bucket.path("results")) {
                var model = UsageHttpUtils.text(result, "model");
                var creation = result.path("cache_creation");
                var cacheWrite = UsageHttpUtils.number(creation, "ephemeral_5m_input_tokens")
                        + UsageHttpUtils.number(creation, "ephemeral_1h_input_tokens");
                snapshot.tokens(new TokenUsage(
                        model == null ? "unknown" : model,
                        day,
                        UsageHttpUtils.number(result, "uncached_input_tokens"),
                        UsageHttpUtils.number(result, "cache_read_input_tokens"),
                        cacheWrite,
                        UsageHttpUtils.number(result, "output_tokens")));
            }
        }
    }

    private static void readCost(JsonNode page, UsageSnapshot.Builder snapshot) {
        for (var bucket : page.path("data")) {
            var day = UsageHttpUtils.dayOf(UsageHttpUtils.text(bucket, "starting_at"));
            for (var result : bucket.path("results")) {
                var amount = UsageHttpUtils.text(result, "amount");
                if (amount == null) {
                    continue;
                }
                var currency = UsageHttpUtils.text(result, "currency");
                // The API reports amounts in the lowest currency unit (cents) as a decimal string
                var money = new Money(
                        new BigDecimal(amount).movePointLeft(CENTS_SCALE), currency == null ? "USD" : currency);
                snapshot.cost(new CostLine(itemOf(result), day, money));
            }
        }
    }

    private static String itemOf(JsonNode result) {
        for (var field : new String[] {"description", "model", "cost_type"}) {
            var value = UsageHttpUtils.text(result, field);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "total";
    }
}
