package tungnn.tutor.java.sample.anthropic;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import tungnn.tutor.java.testing.StubServer;

// StubServer always answers application/json without extra headers; SSE and retry-after need both
public final class ScriptedServer implements AutoCloseable {

    public record Reply(int status, Map<String, String> headers, String body) {
        public static Reply json(int status, String body, Map<String, String> headers) {
            var all = new HashMap<>(headers);
            all.put("Content-Type", "application/json");
            return new Reply(status, all, body);
        }

        public static Reply json(String body) {
            return json(200, body, Map.of());
        }

        public static Reply sse(String body) {
            return new Reply(200, Map.of("Content-Type", "text/event-stream"), body);
        }
    }

    private final HttpServer server;
    private final List<StubServer.Request> requests = new CopyOnWriteArrayList<>();

    private ScriptedServer(HttpServer server) {
        this.server = server;
    }

    public static ScriptedServer start(Function<StubServer.Request, Reply> handler) {
        try {
            var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            var scripted = new ScriptedServer(server);
            server.createContext("/", exchange -> scripted.handle(exchange, handler));
            server.start();
            return scripted;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public List<StubServer.Request> requests() {
        return requests;
    }

    private void handle(HttpExchange exchange, Function<StubServer.Request, Reply> handler) throws IOException {
        var uri = exchange.getRequestURI();
        var request = new StubServer.Request(
                exchange.getRequestMethod(),
                uri.getPath(),
                uri.getRawQuery(),
                Map.copyOf(exchange.getRequestHeaders()),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        requests.add(request);
        var reply = handler.apply(request);
        reply.headers().forEach(exchange.getResponseHeaders()::add);
        var bytes = reply.body().getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(reply.status(), bytes.length);
        try (var out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
