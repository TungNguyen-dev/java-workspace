package tungnn.tutor.java.infra.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PipelineTest {

    private static PipelineStep step(String name, List<String> events) {
        return new PipelineStep() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public void execute(PipelineContext ctx) {
                events.add("run " + name);
            }
        };
    }

    private static StepInterceptor tracing(String label, List<String> events) {
        return (step, ctx, next) -> {
            events.add("before " + label + " " + step.name());
            next.proceed();
            events.add("after " + label + " " + step.name());
        };
    }

    @Test
    void shouldRunTheStepsInOrderAndWrapThemWithTheFirstInterceptorOutermost() throws Exception {
        var events = new ArrayList<String>();
        var pipeline = Pipeline.builder()
                .intercept(tracing("outer", events))
                .intercept(tracing("inner", events))
                .step(step("a", events))
                .step(step("b", events))
                .build();

        pipeline.run(new PipelineContext("run-1"));

        assertThat(events)
                .containsExactly(
                        "before outer a",
                        "before inner a",
                        "run a",
                        "after inner a",
                        "after outer a",
                        "before outer b",
                        "before inner b",
                        "run b",
                        "after inner b",
                        "after outer b");
    }

    @Test
    void shouldNotRunLaterStepsAfterAFailureAndRethrowTheOriginalException() {
        var events = new ArrayList<String>();
        var failing = new PipelineStep() {
            @Override
            public String name() {
                return "failing";
            }

            @Override
            public void execute(PipelineContext ctx) throws IOException {
                throw new IOException("boom");
            }
        };
        var pipeline = Pipeline.builder()
                .step(step("a", events))
                .step(failing)
                .step(step("c", events))
                .build();

        assertThatThrownBy(() -> pipeline.run(new PipelineContext("run-2")))
                .isInstanceOf(IOException.class)
                .hasMessage("boom");
        assertThat(events).containsExactly("run a");
    }

    @Test
    void shouldLetAnInterceptorSkipTheStep() throws Exception {
        var events = new ArrayList<String>();
        var pipeline = Pipeline.builder()
                .intercept((step, ctx, next) -> events.add("skipped " + step.name()))
                .step(step("a", events))
                .build();

        pipeline.run(new PipelineContext("run-3"));

        assertThat(events).containsExactly("skipped a");
    }

    @Test
    void shouldShareValuesBetweenStepsThroughTypedKeys() throws Exception {
        var key = ContextKey.of("markdown", String.class);
        var seen = new ArrayList<String>();
        var writer = new PipelineStep() {
            @Override
            public String name() {
                return "writer";
            }

            @Override
            public void execute(PipelineContext ctx) {
                ctx.put(key, "# Title");
            }
        };
        var reader = new PipelineStep() {
            @Override
            public String name() {
                return "reader";
            }

            @Override
            public void execute(PipelineContext ctx) {
                seen.add(ctx.require(key));
            }
        };

        Pipeline.builder().step(writer).step(reader).build().run(new PipelineContext("run-4"));

        assertThat(seen).containsExactly("# Title");
    }
}
