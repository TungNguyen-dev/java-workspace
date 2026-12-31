package tungnn.tutor.java.spring.amqp;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import tungnn.tutor.java.spring.amqp.interfaces.Listeners;
import tungnn.tutor.java.spring.amqp.interfaces.MessageController;

@SpringBootTest
@Testcontainers
class MessagingTest {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:4-management");

    @Autowired
    MessageController controller;

    @Autowired
    Listeners listeners;

    @Test
    void routesMessagesAndDeadLettersFailures() throws InterruptedException {
        controller.sendTask("build");
        controller.sendTask("fail-build");
        controller.sendEvent("created");

        await(() -> !listeners.tasks().isEmpty()
                && !listeners.events().isEmpty()
                && !listeners.deadLetters().isEmpty());

        assertThat(listeners.tasks()).containsExactly("build");
        assertThat(listeners.events()).containsExactly("created");
        assertThat(listeners.deadLetters()).containsExactly("fail-build");
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(100);
        }
    }
}
