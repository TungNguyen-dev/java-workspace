package tungnn.tutor.java.spring.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import tungnn.tutor.java.spring.kafka.domain.OrderEvent;
import tungnn.tutor.java.spring.kafka.interfaces.OrderController;
import tungnn.tutor.java.spring.kafka.interfaces.OrderListener;

@SpringBootTest
@Testcontainers
class OrderFlowTest {

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");

    @Autowired
    OrderController controller;

    @Autowired
    OrderListener listener;

    @Test
    void processesValidOrdersAndDeadLettersInvalidOnes() throws InterruptedException {
        controller.publish(new OrderEvent("ok", 1));
        controller.publish(new OrderEvent("bad", 0));

        await(() -> !listener.processed().isEmpty() && !listener.deadLettered().isEmpty());

        assertThat(listener.processed()).containsExactly(new OrderEvent("ok", 1));
        assertThat(listener.deadLettered()).containsExactly(new OrderEvent("bad", 0));
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(100);
        }
    }
}
