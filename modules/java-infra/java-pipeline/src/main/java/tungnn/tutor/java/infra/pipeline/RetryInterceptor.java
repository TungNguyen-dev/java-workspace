package tungnn.tutor.java.infra.pipeline;

import java.time.Duration;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RetryInterceptor implements StepInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(RetryInterceptor.class);

    @FunctionalInterface
    public interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    private final int maxAttempts;
    private final Set<String> retryableSteps;
    private final Predicate<Exception> retryOn;
    private final Duration backoff;
    private final Sleeper sleeper;

    public RetryInterceptor(
            int maxAttempts, Set<String> retryableSteps, Predicate<Exception> retryOn, Duration backoff) {
        this(maxAttempts, retryableSteps, retryOn, backoff, duration -> Thread.sleep(duration));
    }

    public RetryInterceptor(
            int maxAttempts,
            Set<String> retryableSteps,
            Predicate<Exception> retryOn,
            Duration backoff,
            Sleeper sleeper) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        this.maxAttempts = maxAttempts;
        this.retryableSteps = Set.copyOf(retryableSteps);
        this.retryOn = Objects.requireNonNull(retryOn, "retryOn must not be null");
        this.backoff = Objects.requireNonNull(backoff, "backoff must not be null");
        this.sleeper = Objects.requireNonNull(sleeper, "sleeper must not be null");
    }

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        if (!retryableSteps.contains(step.name())) {
            next.proceed();
            return;
        }
        for (var attempt = 1; ; attempt++) {
            try {
                next.proceed();
                return;
            } catch (Exception e) {
                if (attempt >= maxAttempts || !retryOn.test(e)) {
                    throw e;
                }
                LOGGER.warn(
                        "[{}] {} failed (attempt {}/{}), retrying: {}",
                        ctx.runId(),
                        step.name(),
                        attempt,
                        maxAttempts,
                        e.getMessage());
                try {
                    sleeper.sleep(backoff.multipliedBy(attempt));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    e.addSuppressed(interrupted);
                    throw e;
                }
            }
        }
    }
}
