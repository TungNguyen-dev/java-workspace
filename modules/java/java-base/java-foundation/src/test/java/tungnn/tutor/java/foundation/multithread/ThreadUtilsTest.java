package tungnn.tutor.java.foundation.multithread;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ThreadUtilsTest {

    @Test
    void sleepsForTheGivenDuration() {
        long start = System.nanoTime();

        ThreadUtils.sleep(Duration.ofMillis(30));

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofMillis(25));
    }

    @Test
    void interruptRestoresFlagAndFailsFast() {
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> ThreadUtils.sleep(1000))
                    .isInstanceOf(IllegalStateException.class)
                    .hasCauseInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void rejectsNullDuration() {
        assertThatThrownBy(() -> ThreadUtils.sleep((Duration) null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void sleepsForSubMillisecondDurations() {
        var start = System.nanoTime();

        ThreadUtils.sleep(Duration.ofNanos(900_000));

        assertThat(System.nanoTime() - start).isGreaterThanOrEqualTo(900_000);
    }
}
