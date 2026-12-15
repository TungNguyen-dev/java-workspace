package tungnn.tutor.java.tool.tcmbooktrans.service.pipeline;

import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.infra.pipeline.StepInterceptor;

public final class SkipInterceptor implements StepInterceptor {

    private final StepRecorder recorder;

    public SkipInterceptor(StepRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        if (!(step instanceof RunnerStep runnerStep)) {
            next.proceed();
            return;
        }
        var state = ctx.require(TcmContextKeys.STATE);
        var skipReason = runnerStep.runner().skipReason(state);
        if (skipReason.isEmpty()) {
            next.proceed();
            return;
        }
        var reason = skipReason.get();
        if (runnerStep.step().selectable()) {
            state.skipped().add(runnerStep.step().cliName() + ": " + reason);
        }
        recorder.skip(runnerStep.step(), Character.toUpperCase(reason.charAt(0)) + reason.substring(1));
    }
}
