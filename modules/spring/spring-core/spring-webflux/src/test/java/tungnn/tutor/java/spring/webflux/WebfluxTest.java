package tungnn.tutor.java.spring.webflux;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.reactive.function.client.WebClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebfluxTest {

    @LocalServerPort
    int port;

    @Test
    void servesFunctionalRoutesAndProxiesWithWebClient() {
        WebClient client = WebClient.create("http://localhost:" + port);

        assertThat(client.get()
                        .uri("/fn/hello/Ann")
                        .retrieve()
                        .bodyToMono(String.class)
                        .block())
                .contains("Hello Ann");
        assertThat(client.get()
                        .uri("/fn/proxy")
                        .retrieve()
                        .bodyToMono(String.class)
                        .block())
                .isEqualTo("Stay hungry");
    }

    @Test
    void streamsServerSentEvents() {
        var events = WebClient.create("http://localhost:" + port)
                .get()
                .uri("/api/quotes/stream")
                .retrieve()
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {})
                .take(2)
                .map(ServerSentEvent::data)
                .collectList()
                .block(Duration.ofSeconds(10));

        assertThat(events).containsExactly("Stay hungry", "Keep it simple");
    }
}
