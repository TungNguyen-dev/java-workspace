package tungnn.tutor.java.infra.pipeline;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MetricsInterceptor implements StepInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(MetricsInterceptor.class);

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        var start = System.nanoTime();
        var status = StepMetric.Status.OK;
        LOGGER.info("[{}] start {}", ctx.runId(), step.name());
        try {
            next.proceed();
        } catch (Exception | Error e) {
            status = StepMetric.Status.ERROR;
            LOGGER.error("[{}] error {}: {}", ctx.runId(), step.name(), e.getMessage());
            throw e;
        } finally {
            var elapsed = Duration.ofNanos(System.nanoTime() - start);
            ctx.metrics().record(new StepMetric(step.name(), status, elapsed));
            LOGGER.info("[{}] end {} {} in {} ms", ctx.runId(), step.name(), status, elapsed.toMillis());
        }
    }
}
