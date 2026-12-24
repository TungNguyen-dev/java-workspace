package tungnn.tutor.java.core.sample.net;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

public class HttpClientSample {

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    static void main() throws IOException, InterruptedException {
        HttpServer server = startServer();
        try {
            URI uri = URI.create("http://localhost:" + server.getAddress().getPort() + "/");
            simpleGet(uri);
            asyncGet(uri);
        } finally {
            server.stop(0);
        }
    }

    private static HttpServer startServer() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            byte[] body = "Hello from the local HttpServer".getBytes(StandardCharsets.UTF_8);
            try (exchange) {
                exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        return server;
    }

    private static void simpleGet(URI uri) throws IOException, InterruptedException {
        HttpRequest request = buildGetRequest(uri);

        HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println(response.statusCode());
        System.out.println(response.body());
    }

    private static void asyncGet(URI uri) {
        HttpRequest request = buildGetRequest(uri);

        HTTP_CLIENT
                .sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(HttpResponse::body)
                .thenAccept(System.out::println)
                .join();
    }

    private static HttpRequest buildGetRequest(URI uri) {
        return HttpRequest.newBuilder().uri(uri).GET().build();
    }
}
