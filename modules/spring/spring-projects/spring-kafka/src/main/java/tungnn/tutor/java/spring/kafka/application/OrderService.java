package tungnn.tutor.java.spring.kafka.application;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tungnn.tutor.java.spring.kafka.domain.OrderEvent;

@Service
public class OrderService {

    public static final String TOPIC = "orders";

    private final KafkaTemplate<String, Object> kafka;

    public OrderService(KafkaTemplate<String, Object> kafka) {
        this.kafka = kafka;
    }

    public void publish(OrderEvent event) {
        kafka.send(TOPIC, event.id(), event);
    }
}
