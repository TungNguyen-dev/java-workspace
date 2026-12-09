package tungnn.tutor.java.spring.amqp;

import java.util.List;
import java.util.Map;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MessageController {

    private final RabbitTemplate rabbit;
    private final Listeners listeners;

    public MessageController(RabbitTemplate rabbit, Listeners listeners) {
        this.rabbit = rabbit;
        this.listeners = listeners;
    }

    @PostMapping("/tasks/{name}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void sendTask(@PathVariable String name) {
        rabbit.convertAndSend(RabbitConfig.TASK_EXCHANGE, "task", name);
    }

    @PostMapping("/events/{type}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void sendEvent(@PathVariable String type) {
        rabbit.convertAndSend(RabbitConfig.EVENT_EXCHANGE, "user." + type, type);
    }

    @GetMapping("/messages")
    public Map<String, List<String>> messages() {
        return Map.of(
                "tasks", listeners.tasks(),
                "events", listeners.events(),
                "deadLetters", listeners.deadLetters());
    }
}
