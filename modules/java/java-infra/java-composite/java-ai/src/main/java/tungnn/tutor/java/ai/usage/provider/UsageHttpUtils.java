package tungnn.tutor.java.ai.usage.provider;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.StringJoiner;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.ai.usage.spi.UsageException;

public final class UsageHttpUtils {

    public static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static final int MAX_ERROR_BODY = 300;

    private UsageHttpUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static HttpClient newClient(Duration timeout) {
        var connect = timeout.compareTo(Duration.ofSeconds(10)) < 0 ? timeout : Duration.ofSeconds(10);
        return HttpClient.newBuilder().connectTimeout(connect).build();
    }

    public static String query(String... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("Query needs key/value pairs");
        }
        var joiner = new StringJoiner("&");
        for (int i = 0; i < keyValues.length; i += 2) {
            joiner.add(encode(keyValues[i]) + "=" + encode(keyValues[i + 1]));
        }
        return joiner.toString();
    }

    public static String joinUrl(String base, String path) {
        var trimmed = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        return trimmed + path;
    }

    public static JsonNode getJson(HttpClient client, String url, Map<String, String> headers, Duration timeout)
            throws UsageException {
        var builder = HttpRequest.newBuilder(URI.create(url)).timeout(timeout).GET();
        headers.forEach(builder::header);
        return send(client, builder.build());
    }

    public static JsonNode postJson(
            HttpClient client, String url, Map<String, String> headers, String body, Duration timeout)
            throws UsageException {
        var builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        headers.forEach(builder::header);
        return send(client, builder.build());
    }

    public static String text(JsonNode node, String field) {
        var value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    public static long number(JsonNode node, String field) {
        var value = node.path(field);
        return value.isMissingNode() || value.isNull() ? 0 : value.asLong();
    }

    public static LocalDate dayOf(String timestamp) {
        return timestamp == null
                ? null
                : Instant.parse(timestamp).atZone(ZoneOffset.UTC).toLocalDate();
    }

    private static JsonNode send(HttpClient client, HttpRequest request) throws UsageException {
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UsageException("Request interrupted: " + request.uri().getHost(), e);
        } catch (IOException e) {
            throw new UsageException(
                    "Request to " + request.uri().getHost() + " failed: "
                            + e.getClass().getSimpleName() + " " + e.getMessage(),
                    e);
        }
        var status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new UsageException(
                    "HTTP " + status + " from " + request.uri().getHost() + ": " + abbreviate(response.body()));
        }
        try {
            return MAPPER.readTree(response.body());
        } catch (JacksonException e) {
            throw new UsageException("Invalid JSON from " + request.uri().getHost() + ": " + e.getOriginalMessage(), e);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String abbreviate(String body) {
        if (body == null) {
            return "";
        }
        var flat = body.replaceAll("\\s+", " ").strip();
        return flat.length() <= MAX_ERROR_BODY ? flat : flat.substring(0, MAX_ERROR_BODY) + "...";
    }
}
