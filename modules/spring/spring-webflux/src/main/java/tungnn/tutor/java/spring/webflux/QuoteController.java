package tungnn.tutor.java.spring.webflux;

import java.time.Duration;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/quotes")
public class QuoteController {

    private static final List<String> QUOTES = List.of("Stay hungry", "Keep it simple", "Ship it");

    @GetMapping
    public Flux<String> all() {
        return Flux.fromIterable(QUOTES);
    }

    @GetMapping("/{index}")
    public Mono<String> one(@PathVariable int index) {
        return Mono.justOrEmpty(index >= 0 && index < QUOTES.size() ? QUOTES.get(index) : null);
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream() {
        return Flux.interval(Duration.ofSeconds(1)).map(tick -> QUOTES.get((int) (tick % QUOTES.size())));
    }
}
