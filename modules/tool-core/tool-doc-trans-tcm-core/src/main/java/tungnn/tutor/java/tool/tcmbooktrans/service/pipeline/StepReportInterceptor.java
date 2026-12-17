package tungnn.tutor.java.tool.tcmbooktrans.service.pipeline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.infra.pipeline.StepInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.step.TcmContextKeys;
import tungnn.tutor.java.tool.tcmbooktrans.step.WorkflowStep;

public final class StepReportInterceptor implements StepInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepReportInterceptor.class);

    private final StepRecorder recorder;

    public StepReportInterceptor(StepRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        if (!(step instanceof WorkflowStep runnerStep)) {
            next.proceed();
            return;
        }
        var state = ctx.require(TcmContextKeys.STATE);
        var cliName = runnerStep.step().cliName();
        LOGGER.info("[{}] {}", cliName, runnerStep.description(state));
        ctx.remove(TcmContextKeys.OUTCOME);
        var inactive = runnerStep.step().selectable() && !state.runs(runnerStep.step());
        recorder.begin(cliName, runnerStep.step(), state.document(), inactive);
        try {
            next.proceed();
        } catch (Exception | Error e) {
            recorder.fail(e);
            throw e;
        }
        var outcome = ctx.require(TcmContextKeys.OUTCOME);
        recorder.finish(outcome.gate(), outcome.document(), outcome.output(), outcome.details());
    }
}
