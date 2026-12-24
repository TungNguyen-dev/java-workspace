package tungnn.tutor.java.foundation.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import tungnn.tutor.java.foundation.codec.EncodingUtils;

public final class HttpUtils {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private HttpUtils() {}

    public static HttpResult get(String url) {
        return get(url, Map.of());
    }

    public static HttpResult get(String url, Map<String, String> headers) {
        return send(request(url, Map.of(), headers).GET());
    }

    public static HttpResult postJson(String url, String json, Map<String, String> headers) {
        Objects.requireNonNull(json, "json must not be null");
        return send(request(url, jsonContentType(), headers).POST(HttpRequest.BodyPublishers.ofString(json)));
    }

    public static HttpResult postForm(String url, Map<String, String> form) {
        var defaults = Map.of("Content-Type", "application/x-www-form-urlencoded");
        return send(request(url, defaults, Map.of()).POST(HttpRequest.BodyPublishers.ofString(buildQuery(form))));
    }

    public static HttpResult put(String url, String json, Map<String, String> headers) {
        Objects.requireNonNull(json, "json must not be null");
        return send(request(url, jsonContentType(), headers).PUT(HttpRequest.BodyPublishers.ofString(json)));
    }

    public static HttpResult delete(String url, Map<String, String> headers) {
        return send(request(url, Map.of(), headers).DELETE());
    }

    public static Path download(String url, Path target) {
        Objects.requireNonNull(target, "target must not be null");
        var response = exchange(request(url, Map.of(), Map.of()).GET(), HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (!isSuccessStatus(response.statusCode())) {
                throw new IllegalStateException("Download failed with status " + response.statusCode() + ": " + url);
            }
            var directory = target.toAbsolutePath().getParent();
            Files.createDirectories(directory);
            // Write to a sibling file first so an interrupted transfer never leaves a truncated target
            var partial = Files.createTempFile(directory, "download-", ".part");
            try {
                Files.copy(body, partial, StandardCopyOption.REPLACE_EXISTING);
                return Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(partial);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to download: " + url, e);
        }
    }

    public static String buildQuery(Map<String, String> params) {
        Objects.requireNonNull(params, "params must not be null");
        return params.entrySet().stream()
                .map(entry -> EncodingUtils.urlEncode(entry.getKey()) + "=" + EncodingUtils.urlEncode(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    public static String withQuery(String url, Map<String, String> params) {
        Objects.requireNonNull(url, "url must not be null");
        var query = buildQuery(params);
        if (query.isEmpty()) {
            return url;
        }
        int hash = url.indexOf('#');
        var base = hash < 0 ? url : url.substring(0, hash);
        var fragment = hash < 0 ? "" : url.substring(hash);
        var separator = base.endsWith("?") || base.endsWith("&") ? "" : base.contains("?") ? "&" : "?";
        return base + separator + query + fragment;
    }

    private static Map<String, String> jsonContentType() {
        return Map.of("Content-Type", "application/json; charset=UTF-8");
    }

    private static HttpRequest.Builder request(String url, Map<String, String> defaults, Map<String, String> headers) {
        Objects.requireNonNull(url, "url must not be null");
        Objects.requireNonNull(headers, "headers must not be null");

        var builder = HttpRequest.newBuilder(URI.create(url)).timeout(REQUEST_TIMEOUT);
        // setHeader replaces, so caller headers override the defaults
        defaults.forEach(builder::setHeader);
        headers.forEach(builder::setHeader);
        return builder;
    }

    private static HttpResult send(HttpRequest.Builder builder) {
        var response = exchange(builder, HttpResponse.BodyHandlers.ofString());
        return new HttpResult(response.statusCode(), response.headers().map(), response.body());
    }

    private static <T> HttpResponse<T> exchange(HttpRequest.Builder builder, HttpResponse.BodyHandler<T> handler) {
        var request = builder.build();
        try {
            return CLIENT.send(request, handler);
        } catch (IOException e) {
            throw new UncheckedIOException("HTTP request failed: " + request.uri(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("HTTP request interrupted: " + request.uri(), e);
        }
    }

    private static boolean isSuccessStatus(int status) {
        return status >= 200 && status < 300;
    }

    public record HttpResult(int status, Map<String, List<String>> headers, String body) {

        public boolean isSuccess() {
            return isSuccessStatus(status);
        }
    }
}
