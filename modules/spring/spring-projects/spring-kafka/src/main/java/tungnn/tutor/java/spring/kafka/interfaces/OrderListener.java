package tungnn.tutor.java.spring.kafka.interfaces;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.stereotype.Component;
import tungnn.tutor.java.spring.kafka.application.OrderService;
import tungnn.tutor.java.spring.kafka.domain.OrderEvent;

@Component
public class OrderListener {

    private static final Logger log = LoggerFactory.getLogger(OrderListener.class);

    private final List<OrderEvent> processed = new CopyOnWriteArrayList<>();
    private final List<OrderEvent> deadLettered = new CopyOnWriteArrayList<>();

    @RetryableTopic(attempts = "3", backOff = @BackOff(delay = 500))
    @KafkaListener(topics = OrderService.TOPIC, groupId = "orders-demo")
    public void onOrder(OrderEvent event) {
        if (event.quantity() <= 0) {
            throw new IllegalArgumentException("Quantity must be positive: " + event.id());
        }
        log.info("Processed order {}", event.id());
        processed.add(event);
    }

    @DltHandler
    public void onDeadLetter(OrderEvent event) {
        log.warn("Order {} moved to the dead letter topic", event.id());
        deadLettered.add(event);
    }

    public List<OrderEvent> processed() {
        return processed;
    }

    public List<OrderEvent> deadLettered() {
        return deadLettered;
    }
}
