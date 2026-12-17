package tungnn.tutor.java.tool.doctrans.tcm.step;

import tungnn.tutor.java.infra.pipeline.ContextKey;

public final class StepContextKeys {

    public static final ContextKey<PipelineState> STATE = ContextKey.of("state", PipelineState.class);
    public static final ContextKey<StepOutcome> OUTCOME = ContextKey.of("outcome", StepOutcome.class);

    private StepContextKeys() {
        throw new UnsupportedOperationException("Utility class");
    }
}
