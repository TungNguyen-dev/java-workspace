package tungnn.tutor.java.spring.webflux;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
public class RouterConfig {

    @Bean
    public RouterFunction<ServerResponse> routes(
            WebClient.Builder builder, @Value("${server.port:8082}") int configuredPort) {
        return RouterFunctions.route()
                .GET(
                        "/fn/hello/{name}",
                        request -> ServerResponse.ok()
                                .bodyValue(Map.of("greeting", "Hello " + request.pathVariable("name"))))
                .GET("/fn/proxy", request -> {
                    int port = request.uri().getPort() > 0 ? request.uri().getPort() : configuredPort;
                    return ServerResponse.ok()
                            .body(
                                    builder.baseUrl("http://localhost:" + port)
                                            .build()
                                            .get()
                                            .uri("/api/quotes/0")
                                            .retrieve()
                                            .bodyToMono(String.class),
                                    String.class);
                })
                .build();
    }
}
