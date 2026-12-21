package tungnn.tutor.java.infra.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MetricsInterceptorTest {

    private static PipelineStep step(String name, boolean fails) {
        return new PipelineStep() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public void execute(PipelineContext ctx) {
                if (fails) {
                    throw new IllegalStateException("broken");
                }
            }
        };
    }

    @Test
    void shouldRecordAnOkMetricPerStep() throws Exception {
        var ctx = new PipelineContext("run");

        Pipeline.builder()
                .intercept(new MetricsInterceptor())
                .step(step("a", false))
                .step(step("b", false))
                .build()
                .run(ctx);

        assertThat(ctx.metrics().all())
                .extracting(StepMetric::step, StepMetric::status)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("a", StepMetric.Status.OK),
                        org.assertj.core.groups.Tuple.tuple("b", StepMetric.Status.OK));
        assertThat(ctx.metrics().all())
                .allSatisfy(m -> assertThat(m.elapsed()).isGreaterThanOrEqualTo(java.time.Duration.ZERO));
    }

    @Test
    void shouldRecordAnErrorMetricAndRethrowWhenTheStepFails() {
        var ctx = new PipelineContext("run");
        var pipeline = Pipeline.builder()
                .intercept(new MetricsInterceptor())
                .step(step("bad", true))
                .build();

        assertThatThrownBy(() -> pipeline.run(ctx)).isInstanceOf(IllegalStateException.class);

        assertThat(ctx.metrics().all()).singleElement().satisfies(metric -> {
            assertThat(metric.step()).isEqualTo("bad");
            assertThat(metric.status()).isEqualTo(StepMetric.Status.ERROR);
        });
    }
}
