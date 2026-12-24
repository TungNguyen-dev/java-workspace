package tungnn.tutor.java.tool.doctrans.tcm.service.pipeline;

import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.infra.pipeline.StepInterceptor;
import tungnn.tutor.java.tool.doctrans.tcm.step.StepContextKeys;
import tungnn.tutor.java.tool.doctrans.tcm.step.WorkflowStep;

public final class SkipInterceptor implements StepInterceptor {

    private final StepRecorder recorder;

    public SkipInterceptor(StepRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        if (!(step instanceof WorkflowStep workflowStep)) {
            next.proceed();
            return;
        }
        var state = ctx.require(StepContextKeys.STATE);
        if (!workflowStep.selected(state)) {
            // left out by the user, or dropped by the engine rules and already reported as skipped
            return;
        }
        var skipReason = workflowStep.skipReason(state);
        if (skipReason.isEmpty()) {
            next.proceed();
            return;
        }
        var reason = skipReason.get();
        if (workflowStep.step().selectable()) {
            state.skipped().add(workflowStep.step().cliName() + ": " + reason);
        }
        recorder.skip(workflowStep.step(), Character.toUpperCase(reason.charAt(0)) + reason.substring(1));
    }
}
