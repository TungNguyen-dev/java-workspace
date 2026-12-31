package tungnn.tutor.java.spring.dataredis;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tungnn.tutor.java.spring.dataredis.interfaces.RedisController;

@SpringBootTest
@Testcontainers
class RedisDemoTest {

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7").withExposedPorts(6379);

    @Autowired
    RedisController controller;

    @Test
    void countsStoresSessionsAndReceivesMessages() throws InterruptedException {
        assertThat(controller.increment("visits")).isEqualTo(1);
        assertThat(controller.increment("visits")).isEqualTo(2);

        controller.login("ann");
        assertThat(controller.sessionsOf("ann")).hasSize(1);

        controller.publish("hello");
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (controller.messages().isEmpty() && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(controller.messages()).containsExactly("hello");
    }
}
