package tungnn.tutor.java.infra.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RetryInterceptorTest {

    private static final class Flaky implements PipelineStep {

        private final String name;
        private final int failures;
        private final Exception error;
        final AtomicInteger calls = new AtomicInteger();

        Flaky(String name, int failures, Exception error) {
            this.name = name;
            this.failures = failures;
            this.error = error;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void execute(PipelineContext ctx) throws Exception {
            if (calls.incrementAndGet() <= failures) {
                throw error;
            }
        }
    }

    private static RetryInterceptor retry(int attempts, List<Duration> sleeps) {
        return new RetryInterceptor(
                attempts, Set.of("flaky"), e -> e instanceof IOException, Duration.ofMillis(500), sleeps::add);
    }

    private static void run(RetryInterceptor retry, PipelineStep step) throws Exception {
        Pipeline.builder().intercept(retry).step(step).build().run(new PipelineContext("run"));
    }

    @Test
    void shouldRetryUntilTheStepSucceedsWithGrowingBackoff() throws Exception {
        var sleeps = new ArrayList<Duration>();
        var step = new Flaky("flaky", 2, new IOException("down"));

        run(retry(3, sleeps), step);

        assertThat(step.calls).hasValue(3);
        assertThat(sleeps).containsExactly(Duration.ofMillis(500), Duration.ofMillis(1000));
    }

    @Test
    void shouldGiveUpAfterTheMaximumAttemptsAndRethrow() {
        var step = new Flaky("flaky", 10, new IOException("down"));

        assertThatThrownBy(() -> run(retry(3, new ArrayList<>()), step))
                .isInstanceOf(IOException.class)
                .hasMessage("down");
        assertThat(step.calls).hasValue(3);
    }

    @Test
    void shouldNotRetryAnExceptionThePredicateRejects() {
        var step = new Flaky("flaky", 10, new IllegalArgumentException("bad config"));

        assertThatThrownBy(() -> run(retry(3, new ArrayList<>()), step)).isInstanceOf(IllegalArgumentException.class);
        assertThat(step.calls).hasValue(1);
    }

    @Test
    void shouldNotRetryAStepThatIsNotListed() {
        var step = new Flaky("other", 10, new IOException("down"));

        assertThatThrownBy(() -> run(retry(3, new ArrayList<>()), step)).isInstanceOf(IOException.class);
        assertThat(step.calls).hasValue(1);
    }

    @Test
    void shouldRejectFewerThanOneAttempt() {
        assertThatThrownBy(() -> retry(0, new ArrayList<>())).isInstanceOf(IllegalArgumentException.class);
    }
}
