package tungnn.tutor.java.spring.kafka;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final KafkaTemplate<String, Object> kafka;
    private final OrderListener listener;

    public OrderController(KafkaTemplate<String, Object> kafka, OrderListener listener) {
        this.kafka = kafka;
        this.listener = listener;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void publish(@RequestBody OrderEvent event) {
        kafka.send(OrderListener.TOPIC, event.id(), event);
    }

    @GetMapping
    public Map<String, List<OrderEvent>> status() {
        return Map.of("processed", listener.processed(), "deadLettered", listener.deadLettered());
    }
}
