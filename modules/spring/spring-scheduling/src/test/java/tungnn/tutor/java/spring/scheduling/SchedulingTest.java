package tungnn.tutor.java.spring.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "demo.heartbeat-rate=50ms")
class SchedulingTest {

    @Autowired
    Heartbeat heartbeat;

    @Autowired
    ReportService reports;

    @Test
    void runsScheduledAndAsyncWork() throws Exception {
        assertThat(reports.generate("sales").get(5, TimeUnit.SECONDS))
                .startsWith("sales built on report-")
                .endsWith("virtual=true");

        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (heartbeat.beats() < 3 && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertThat(heartbeat.beats()).isGreaterThanOrEqualTo(3);
    }
}
