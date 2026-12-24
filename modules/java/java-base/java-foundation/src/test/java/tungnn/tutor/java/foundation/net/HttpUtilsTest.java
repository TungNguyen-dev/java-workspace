package tungnn.tutor.java.foundation.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HttpUtilsTest {

    private static HttpServer server;
    private static String baseUrl;

    @BeforeAll
    static void startServer() throws IOException {
        var loopback = InetAddress.getLoopbackAddress();
        server = HttpServer.create(new InetSocketAddress(loopback, 0), 0);
        server.createContext("/echo", exchange -> {
            var request = exchange.getRequestMethod() + "|"
                    + exchange.getRequestHeaders().getFirst("Content-Type") + "|"
                    + exchange.getRequestHeaders().getFirst("X-Test") + "|"
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var response = request.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var out = exchange.getResponseBody()) {
                out.write(response);
            }
        });
        server.createContext("/missing", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();
        var host = loopback.getHostAddress();
        baseUrl = "http://" + (host.contains(":") ? "[" + host + "]" : host) + ":"
                + server.getAddress().getPort();
    }

    @AfterAll
    static void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsRequests() {
        var url = baseUrl + "/echo";

        assertThat(HttpUtils.get(url, Map.of("X-Test", "1")).body()).isEqualTo("GET|null|1|");
        assertThat(HttpUtils.postJson(url, "{}", Map.of()).body())
                .isEqualTo("POST|application/json; charset=UTF-8|null|{}");
        assertThat(HttpUtils.put(url, "{}", Map.of("Content-Type", "text/plain"))
                        .body())
                .isEqualTo("PUT|text/plain|null|{}");
        assertThat(HttpUtils.postForm(url, Map.of("q", "a b")).body())
                .isEqualTo("POST|application/x-www-form-urlencoded|null|q=a+b");
        assertThat(HttpUtils.delete(url, Map.of()).body()).startsWith("DELETE|");
    }

    @Test
    void reportsStatus() {
        assertThat(HttpUtils.get(baseUrl + "/echo").isSuccess()).isTrue();

        var missing = HttpUtils.get(baseUrl + "/missing");

        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.isSuccess()).isFalse();
    }

    @Test
    void downloadsFiles(@TempDir Path dir) throws IOException {
        var target = HttpUtils.download(baseUrl + "/echo", dir.resolve("nested/out.txt"));

        assertThat(Files.readString(target)).startsWith("GET|");
        assertThatThrownBy(() -> HttpUtils.download(baseUrl + "/missing", dir.resolve("none")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(dir.resolve("none")).doesNotExist();
    }

    @Test
    void buildsQueryStrings() {
        var params = new LinkedHashMap<String, String>();
        params.put("q", "a b");
        params.put("x", "&");

        assertThat(HttpUtils.buildQuery(params)).isEqualTo("q=a+b&x=%26");
        assertThat(HttpUtils.withQuery("http://h/p#top", Map.of("a", "1"))).isEqualTo("http://h/p?a=1#top");
        assertThat(HttpUtils.withQuery("http://h/p?z=0", Map.of("a", "1"))).isEqualTo("http://h/p?z=0&a=1");
        assertThat(HttpUtils.withQuery("http://h/p", Map.of())).isEqualTo("http://h/p");
    }

    @Test
    void withQueryDoesNotDoubleTheSeparator() {
        assertThat(HttpUtils.withQuery("http://x/?", Map.of("a", "1"))).isEqualTo("http://x/?a=1");
        assertThat(HttpUtils.withQuery("http://x/?b=2&", Map.of("a", "1"))).isEqualTo("http://x/?b=2&a=1");
    }
}
