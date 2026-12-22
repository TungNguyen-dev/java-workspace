package tungnn.tutor.java.infra.pipeline;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Pipeline {

    private final List<PipelineStep> steps;
    private final List<StepInterceptor> interceptors;

    private Pipeline(List<PipelineStep> steps, List<StepInterceptor> interceptors) {
        this.steps = List.copyOf(steps);
        this.interceptors = List.copyOf(interceptors);
    }

    public static Builder builder() {
        return new Builder();
    }

    public void run(PipelineContext ctx) throws Exception {
        for (var step : steps) {
            invoke(step, ctx, 0);
        }
    }

    private void invoke(PipelineStep step, PipelineContext ctx, int index) throws Exception {
        if (index == interceptors.size()) {
            step.execute(ctx);
            return;
        }
        interceptors.get(index).around(step, ctx, () -> invoke(step, ctx, index + 1));
    }

    public static final class Builder {

        private final List<PipelineStep> steps = new ArrayList<>();
        private final List<StepInterceptor> interceptors = new ArrayList<>();

        public Builder step(PipelineStep step) {
            steps.add(Objects.requireNonNull(step, "step must not be null"));
            return this;
        }

        public Builder intercept(StepInterceptor interceptor) {
            // The interceptor registered first is the outermost one
            interceptors.add(Objects.requireNonNull(interceptor, "interceptor must not be null"));
            return this;
        }

        public Pipeline build() {
            return new Pipeline(steps, interceptors);
        }
    }
}
