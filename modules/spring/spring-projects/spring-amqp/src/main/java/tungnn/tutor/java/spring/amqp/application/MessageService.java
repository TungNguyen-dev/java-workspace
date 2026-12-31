package tungnn.tutor.java.spring.amqp.application;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class MessageService {

    public static final String TASK_EXCHANGE = "demo.tasks";
    public static final String TASK_QUEUE = "demo.tasks.queue";
    public static final String EVENT_EXCHANGE = "demo.events";
    public static final String EVENT_QUEUE = "demo.events.user";
    public static final String DEAD_LETTER_EXCHANGE = "demo.dlx";
    public static final String DEAD_LETTER_QUEUE = "demo.dlq";

    private final RabbitTemplate rabbit;

    public MessageService(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void sendTask(String name) {
        rabbit.convertAndSend(TASK_EXCHANGE, "task", name);
    }

    public void sendEvent(String type) {
        rabbit.convertAndSend(EVENT_EXCHANGE, "user." + type, type);
    }
}
