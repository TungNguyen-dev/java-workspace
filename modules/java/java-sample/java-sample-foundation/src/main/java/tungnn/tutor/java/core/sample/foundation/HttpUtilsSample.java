package tungnn.tutor.java.core.sample.foundation;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import tungnn.tutor.java.foundation.net.HttpUtils;

public class HttpUtilsSample {

    static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/echo", HttpUtilsSample::echo);
        server.start();
        try {
            String url = "http://localhost:" + server.getAddress().getPort() + "/echo";

            print(HttpUtils.get(HttpUtils.withQuery(url, Map.of("q", "java 25"))));
            print(HttpUtils.postJson(url, "{\"name\":\"Ann\"}", Map.of()));
            print(HttpUtils.postForm(url, Map.of("name", "Ann Lee")));
        } finally {
            server.stop(0);
        }
    }

    private static void echo(HttpExchange exchange) throws IOException {
        String request = exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        byte[] response = request.strip().getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, response.length);
        try (OutputStream body = exchange.getResponseBody()) {
            body.write(response);
        }
    }

    private static void print(HttpUtils.HttpResult result) {
        System.out.println(result.status() + " " + result.body());
    }
}
