package tungnn.tutor.java.tool.doctrans.tcm.service.pipeline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.infra.pipeline.StepInterceptor;
import tungnn.tutor.java.tool.doctrans.tcm.step.StepContextKeys;
import tungnn.tutor.java.tool.doctrans.tcm.step.WorkflowStep;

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
        var state = ctx.require(StepContextKeys.STATE);
        var cliName = runnerStep.step().cliName();
        LOGGER.info("[{}] {}", cliName, runnerStep.description(state));
        ctx.remove(StepContextKeys.OUTCOME);
        recorder.begin(cliName, runnerStep.step(), state.document());
        try {
            next.proceed();
        } catch (Exception | Error e) {
            recorder.fail(e);
            throw e;
        }
        var outcome = ctx.require(StepContextKeys.OUTCOME);
        recorder.finish(outcome.gate(), outcome.document(), outcome.output(), outcome.details());
    }
}
