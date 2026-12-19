package tungnn.tutor.java.ai.usage.provider.gemini;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tungnn.tutor.java.ai.config.LlmClientProperties;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.ai.provider.ProviderExtraKeys;
import tungnn.tutor.java.ai.usage.model.CostLine;
import tungnn.tutor.java.ai.usage.model.Money;
import tungnn.tutor.java.ai.usage.model.RequestCount;
import tungnn.tutor.java.ai.usage.model.TokenUsage;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;
import tungnn.tutor.java.ai.usage.provider.UsageHttpUtils;
import tungnn.tutor.java.ai.usage.spi.UsageCapability;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.ai.usage.spi.UsageProvider;

public final class GeminiUsageProvider implements UsageProvider {

    public static final String ID = "gemini";
    public static final String ENV_BILLING_TABLE = "GEMINI_BILLING_TABLE";
    public static final String ENV_BILLING_SERVICE = "GEMINI_BILLING_SERVICE";
    public static final String ENV_MONITORING_URL = "GEMINI_MONITORING_BASE_URL";
    public static final String ENV_BIGQUERY_URL = "GEMINI_BIGQUERY_BASE_URL";
    public static final String DEFAULT_MONITORING_URL = "https://monitoring.googleapis.com";
    public static final String DEFAULT_BIGQUERY_URL = "https://bigquery.googleapis.com";
    public static final String DEFAULT_BILLING_SERVICE = "Gemini API";

    static final String SERVICE_NAME = "generativelanguage.googleapis.com";
    static final String REQUEST_METRIC = "serviceruntime.googleapis.com/api/request_count";
    static final String OUTPUT_TOKEN_METRIC =
            "generativelanguage.googleapis.com/generate_content_usage_output_token_count";

    private static final Pattern TABLE = Pattern.compile("[\\w-]+\\.[\\w-]+\\.[\\w-]+");
    private static final long DAY_SECONDS = Duration.ofDays(1).toSeconds();
    private static final int MAX_PAGES = 20;

    private final AccessTokenSource tokenSource;

    public GeminiUsageProvider() {
        this(new AdcAccessTokenSource());
    }

    public GeminiUsageProvider(AccessTokenSource tokenSource) {
        this.tokenSource = tokenSource;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "Gemini (Google Cloud)";
    }

    @Override
    public Set<UsageCapability> capabilities() {
        return Set.of(UsageCapability.REQUESTS, UsageCapability.TOKENS, UsageCapability.COST);
    }

    @Override
    public String configHint() {
        return "Set " + projectEnv() + " and Application Default Credentials (gcloud auth application-default login);"
                + " optional " + ENV_BILLING_TABLE + " (project.dataset.table of the Cloud Billing BigQuery export)"
                + " for cost";
    }

    @Override
    public boolean isConfigured(UsageContext ctx) {
        return ctx.value(projectEnv()) != null;
    }

    @Override
    public UsageSnapshot fetch(UsageQuery query, UsageContext ctx) throws UsageException {
        var started = System.nanoTime();
        var project = ctx.value(projectEnv());
        if (project == null) {
            throw new UsageException(configHint());
        }
        String token;
        try {
            token = tokenSource.token();
        } catch (IOException | RuntimeException e) {
            throw new UsageException("Application Default Credentials are not available: " + e.getMessage(), e);
        }
        var headers = Map.of("Authorization", "Bearer " + token);
        var client = UsageHttpUtils.newClient(ctx.timeout());
        var snapshot = UsageSnapshot.builder(ID, ctx.clock().instant());

        var monitoring = ctx.value(ENV_MONITORING_URL, DEFAULT_MONITORING_URL);
        readRequests(client, monitoring, project, query, headers, ctx, snapshot);
        readOutputTokens(client, monitoring, project, query, headers, ctx, snapshot);

        var table = ctx.value(ENV_BILLING_TABLE);
        if (table == null) {
            snapshot.warning("Cost skipped: " + ENV_BILLING_TABLE + " is not set (Cloud Billing BigQuery export)");
        } else {
            // UsageService gives the whole provider ctx.timeout(), so cost must give up first to keep the rest
            var budget = ctx.timeout().minus(ctx.timeout().dividedBy(10)).minusNanos(System.nanoTime() - started);
            if (budget.isPositive()) {
                readCost(
                        client,
                        ctx.value(ENV_BIGQUERY_URL, DEFAULT_BIGQUERY_URL),
                        project,
                        table,
                        query,
                        headers,
                        budget,
                        ctx,
                        snapshot);
            } else {
                snapshot.warning("Cost skipped: no time left after the monitoring queries");
            }
        }
        return snapshot.build();
    }

    private static void readRequests(
            HttpClient client,
            String base,
            String project,
            UsageQuery query,
            Map<String, String> headers,
            UsageContext ctx,
            UsageSnapshot.Builder snapshot)
            throws UsageException {
        var filter = "metric.type=\"" + REQUEST_METRIC + "\" AND resource.type=\"consumed_api\""
                + " AND resource.labels.service=\"" + SERVICE_NAME + "\"";
        var series = timeSeries(
                client,
                base,
                project,
                filter,
                "resource.labels.method",
                "metric.labels.response_code",
                query,
                headers,
                ctx);
        var counts = new LinkedHashMap<String, long[]>();
        for (var s : series) {
            var method = label(s.path("resource"), "method");
            var code = label(s.path("metric"), "response_code");
            var total = 0L;
            for (var point : s.path("points")) {
                total += UsageHttpUtils.number(point.path("value"), "int64Value");
            }
            counts.computeIfAbsent(method + "\u0000" + code, k -> new long[1])[0] += total;
        }
        counts.forEach((key, total) -> {
            var parts = key.split("\u0000", -1);
            snapshot.requests(new RequestCount(parts[0], parts[1], total[0]));
        });
        if (series.isEmpty()) {
            snapshot.warning("No request metrics for " + SERVICE_NAME + " in this range");
        }
    }

    private static void readOutputTokens(
            HttpClient client,
            String base,
            String project,
            UsageQuery query,
            Map<String, String> headers,
            UsageContext ctx,
            UsageSnapshot.Builder snapshot)
            throws UsageException {
        // BETA metric: a missing metric or a rejected filter must not fail the whole provider
        List<JsonNode> series;
        try {
            series = timeSeries(
                    client,
                    base,
                    project,
                    "metric.type=\"" + OUTPUT_TOKEN_METRIC + "\"",
                    "metric.labels.model",
                    null,
                    query,
                    headers,
                    ctx);
        } catch (UsageException e) {
            snapshot.warning("Output token metric unavailable: " + e.getMessage());
            return;
        }
        if (series.isEmpty()) {
            snapshot.warning("No output token metrics in this range");
        }
        for (var s : series) {
            var model = label(s.path("metric"), "model");
            for (var point : s.path("points")) {
                var day = UsageHttpUtils.dayOf(UsageHttpUtils.text(point.path("interval"), "startTime"));
                snapshot.tokens(
                        new TokenUsage(model, day, 0, 0, 0, UsageHttpUtils.number(point.path("value"), "int64Value")));
            }
        }
    }

    private static Instant utcDayStart(Instant instant) {
        return instant.truncatedTo(ChronoUnit.DAYS);
    }

    // Monitoring aligns its buckets to the end time, so a UTC midnight end makes every bucket a UTC calendar day
    private static Instant utcDayEnd(Instant instant) {
        var start = utcDayStart(instant);
        return start.equals(instant) ? instant : start.plus(1, ChronoUnit.DAYS);
    }

    private static List<JsonNode> timeSeries(
            HttpClient client,
            String base,
            String project,
            String filter,
            String groupBy1,
            String groupBy2,
            UsageQuery query,
            Map<String, String> headers,
            UsageContext ctx)
            throws UsageException {
        var all = new ArrayList<JsonNode>();
        String pageToken = null;
        for (int i = 0; i < MAX_PAGES; i++) {
            var params = new ArrayList<String>(List.of(
                    "filter",
                    filter,
                    "interval.startTime",
                    utcDayStart(query.from()).toString(),
                    "interval.endTime",
                    utcDayEnd(query.to()).toString(),
                    "aggregation.alignmentPeriod",
                    DAY_SECONDS + "s",
                    "aggregation.perSeriesAligner",
                    "ALIGN_SUM",
                    "aggregation.crossSeriesReducer",
                    "REDUCE_SUM",
                    "aggregation.groupByFields",
                    groupBy1));
            if (groupBy2 != null) {
                params.addAll(List.of("aggregation.groupByFields", groupBy2));
            }
            if (pageToken != null) {
                params.addAll(List.of("pageToken", pageToken));
            }
            var url = UsageHttpUtils.joinUrl(base, "/v3/projects/" + project + "/timeSeries") + "?"
                    + UsageHttpUtils.query(params.toArray(String[]::new));
            var page = UsageHttpUtils.getJson(client, url, headers, ctx.timeout());
            page.path("timeSeries").forEach(all::add);
            pageToken = UsageHttpUtils.text(page, "nextPageToken");
            if (pageToken == null || pageToken.isEmpty()) {
                return all;
            }
        }
        throw new UsageException("Monitoring result exceeds " + MAX_PAGES + " pages");
    }

    private static void readCost(
            HttpClient client,
            String base,
            String project,
            String table,
            UsageQuery query,
            Map<String, String> headers,
            Duration budget,
            UsageContext ctx,
            UsageSnapshot.Builder snapshot)
            throws UsageException {
        if (!TABLE.matcher(table).matches()) {
            throw new UsageException(ENV_BILLING_TABLE + " must look like project.dataset.table");
        }
        var sql = "SELECT CAST(DATE(usage_start_time) AS STRING) AS day, sku.description AS item, currency,"
                + " CAST(SUM(cost) + SUM(IFNULL((SELECT SUM(c.amount) FROM UNNEST(credits) c), 0)) AS STRING) AS amount"
                + " FROM `" + table + "`"
                + " WHERE service.description = @service AND usage_start_time >= @from AND usage_start_time < @to"
                + " GROUP BY day, item, currency ORDER BY day, item";
        var body = UsageHttpUtils.MAPPER.createObjectNode();
        body.put("query", sql);
        body.put("useLegacySql", false);
        body.put("parameterMode", "NAMED");
        body.put("timeoutMs", budget.toMillis() * 8 / 10);
        ArrayNode params = body.putArray("queryParameters");
        params.add(parameter("service", "STRING", ctx.value(ENV_BILLING_SERVICE, DEFAULT_BILLING_SERVICE)));
        // same UTC-day window as the monitoring buckets, so the first and last day are not partial
        params.add(parameter("from", "TIMESTAMP", utcDayStart(query.from()).toString()));
        params.add(parameter("to", "TIMESTAMP", utcDayEnd(query.to()).toString()));

        var url = UsageHttpUtils.joinUrl(base, "/bigquery/v2/projects/" + project + "/queries");
        JsonNode result;
        try {
            result = UsageHttpUtils.postJson(client, url, headers, body.toString(), budget);
        } catch (UsageException e) {
            if (!(e.getCause() instanceof HttpTimeoutException)) {
                throw e;
            }
            snapshot.warning("Billing query did not finish in time, try again");
            return;
        }
        if (!result.path("jobComplete").asBoolean(true)) {
            snapshot.warning("Billing query did not finish in time, try again");
            return;
        }
        var rows = result.path("rows");
        if (!rows.isArray() || rows.isEmpty()) {
            snapshot.warning("No billing rows for service '" + ctx.value(ENV_BILLING_SERVICE, DEFAULT_BILLING_SERVICE)
                    + "' in this range (billing export lags by hours, and the service name must match the export)");
            return;
        }
        for (var row : rows) {
            var f = row.path("f");
            var day = LocalDate.parse(f.path(0).path("v").asText());
            var item = f.path(1).path("v").asText();
            var currency = f.path(2).path("v").asText();
            var amount = f.path(3).path("v").asText();
            snapshot.cost(new CostLine(item, day, Money.of(amount, currency)));
        }
    }

    private static ObjectNode parameter(String name, String type, String value) {
        var node = UsageHttpUtils.MAPPER.createObjectNode();
        node.put("name", name);
        node.putObject("parameterType").put("type", type);
        node.putObject("parameterValue").put("value", value);
        return node;
    }

    private static String label(JsonNode holder, String name) {
        var value = UsageHttpUtils.text(holder.path("labels"), name);
        return value == null ? "" : value;
    }

    private static String projectEnv() {
        return LlmProvider.GOOGLE_GENAI
                .extraEnv()
                .getOrDefault(ProviderExtraKeys.PROJECT, "GOOGLE_CLOUD_PROJECT");
    }
}
