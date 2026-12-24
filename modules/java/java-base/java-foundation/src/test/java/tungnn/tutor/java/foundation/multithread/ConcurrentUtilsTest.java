package tungnn.tutor.java.foundation.multithread;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ConcurrentUtilsTest {

    @Test
    void keepsInputOrder() {
        var result = ConcurrentUtils.executeConcurrently(List.of(3, 1, 2), n -> {
            ThreadUtils.sleep(n * 10L);
            return n * 2;
        });

        assertThat(result).containsExactly(6, 2, 4);
    }

    @Test
    void neverExceedsMaxConcurrency() {
        var running = new AtomicInteger();
        var peak = new AtomicInteger();

        var result = ConcurrentUtils.executeConcurrently(
                12,
                () -> {
                    peak.accumulateAndGet(running.incrementAndGet(), Math::max);
                    ThreadUtils.sleep(10);
                    running.decrementAndGet();
                    return 1;
                },
                3);

        assertThat(result).hasSize(12);
        assertThat(peak.get()).isLessThanOrEqualTo(3);
    }

    @Test
    void waitsForAllTasksAndRethrowsFirstFailure() {
        var finished = new AtomicInteger();

        assertThatThrownBy(() -> ConcurrentUtils.executeConcurrently(List.of(1, 2, 3), n -> {
                    ThreadUtils.sleep(20);
                    finished.incrementAndGet();
                    if (n == 2) {
                        throw new IllegalStateException("task " + n);
                    }
                    return n;
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("task 2");
        assertThat(finished).hasValue(3);
    }

    @Test
    void handlesEmptyInputAndValidatesArguments() {
        assertThat(ConcurrentUtils.executeConcurrently(List.<Integer>of(), n -> n))
                .isEmpty();
        assertThat(ConcurrentUtils.executeConcurrently(0, () -> 1)).isEmpty();
        assertThatThrownBy(() -> ConcurrentUtils.executeConcurrently(-1, () -> 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ConcurrentUtils.executeConcurrently(List.of(1), n -> n, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
