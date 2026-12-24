package tungnn.tutor.java.spring.httpclient;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class CatalogTest {

    static final AtomicInteger calls = new AtomicInteger();
    static HttpServer server;

    @Autowired
    CatalogService catalog;

    @DynamicPropertySource
    static void booksServer(DynamicPropertyRegistry registry) throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/books", exchange -> {
            // The first call fails so that the retry is exercised.
            int status = calls.incrementAndGet() == 1 ? 503 : 200;
            byte[] body = "[{\"id\":1,\"title\":\"Dune\",\"author\":\"Herbert\"}]".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        registry.add(
                "demo.books-url",
                () -> "http://localhost:" + server.getAddress().getPort());
    }

    @AfterAll
    static void stopServer() {
        server.stop(0);
    }

    @Test
    void retriesServerErrors() {
        assertThat(catalog.list()).containsExactly(new Book(1L, "Dune", "Herbert"));
        assertThat(calls).hasValue(2);
    }
}
