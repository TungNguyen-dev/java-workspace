package tungnn.tutor.java.tool.tcmbooktrans.service.pipeline;

import tungnn.tutor.java.infra.pipeline.ContextKey;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.PipelineState;
import tungnn.tutor.java.tool.tcmbooktrans.core.step.StepOutcome;

public final class TcmContextKeys {

    public static final ContextKey<PipelineState> STATE = ContextKey.of("state", PipelineState.class);
    public static final ContextKey<StepOutcome> OUTCOME = ContextKey.of("outcome", StepOutcome.class);

    private TcmContextKeys() {
        throw new UnsupportedOperationException("Utility class");
    }
}
