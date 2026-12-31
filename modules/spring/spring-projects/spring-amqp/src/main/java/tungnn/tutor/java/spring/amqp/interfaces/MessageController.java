package tungnn.tutor.java.spring.amqp.interfaces;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tungnn.tutor.java.spring.amqp.application.MessageService;

@RestController
public class MessageController {

    private final MessageService messageService;
    private final Listeners listeners;

    public MessageController(MessageService messageService, Listeners listeners) {
        this.messageService = messageService;
        this.listeners = listeners;
    }

    @PostMapping("/tasks/{name}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void sendTask(@PathVariable String name) {
        messageService.sendTask(name);
    }

    @PostMapping("/events/{type}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void sendEvent(@PathVariable String type) {
        messageService.sendEvent(type);
    }

    @GetMapping("/messages")
    public Map<String, List<String>> messages() {
        return Map.of(
                "tasks", listeners.tasks(),
                "events", listeners.events(),
                "deadLetters", listeners.deadLetters());
    }
}
