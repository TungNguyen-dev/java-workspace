package tungnn.tutor.java.spring.scheduling;

import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class Heartbeat {

    private static final Logger log = LoggerFactory.getLogger(Heartbeat.class);

    private final AtomicInteger beats = new AtomicInteger();

    @Scheduled(fixedRateString = "${demo.heartbeat-rate}")
    public void beat() {
        log.info("Heartbeat #{}", beats.incrementAndGet());
    }

    @Scheduled(cron = "${demo.cron}")
    public void onCron() {
        log.info("Cron tick after {} heartbeats", beats.get());
    }

    public int beats() {
        return beats.get();
    }
}
