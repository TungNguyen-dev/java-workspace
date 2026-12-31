package tungnn.tutor.java.spring.kafka.interfaces;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tungnn.tutor.java.spring.kafka.application.OrderService;
import tungnn.tutor.java.spring.kafka.domain.OrderEvent;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final OrderListener listener;

    public OrderController(OrderService orderService, OrderListener listener) {
        this.orderService = orderService;
        this.listener = listener;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void publish(@RequestBody OrderEvent event) {
        orderService.publish(event);
    }

    @GetMapping
    public Map<String, List<OrderEvent>> status() {
        return Map.of("processed", listener.processed(), "deadLettered", listener.deadLettered());
    }
}
