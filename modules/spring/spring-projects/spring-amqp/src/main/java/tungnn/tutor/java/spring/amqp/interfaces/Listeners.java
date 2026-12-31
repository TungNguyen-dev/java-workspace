package tungnn.tutor.java.spring.amqp.interfaces;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tungnn.tutor.java.spring.amqp.application.MessageService;

@Component
public class Listeners {

    private final List<String> tasks = new CopyOnWriteArrayList<>();
    private final List<String> events = new CopyOnWriteArrayList<>();
    private final List<String> deadLetters = new CopyOnWriteArrayList<>();

    @RabbitListener(queues = MessageService.TASK_QUEUE)
    public void onTask(String task) {
        if (task.startsWith("fail")) {
            throw new IllegalStateException("Cannot process task: " + task);
        }
        tasks.add(task);
    }

    @RabbitListener(queues = MessageService.EVENT_QUEUE)
    public void onUserEvent(String event) {
        events.add(event);
    }

    @RabbitListener(queues = MessageService.DEAD_LETTER_QUEUE)
    public void onDeadLetter(String message) {
        deadLetters.add(message);
    }

    public List<String> tasks() {
        return tasks;
    }

    public List<String> events() {
        return events;
    }

    public List<String> deadLetters() {
        return deadLetters;
    }
}
