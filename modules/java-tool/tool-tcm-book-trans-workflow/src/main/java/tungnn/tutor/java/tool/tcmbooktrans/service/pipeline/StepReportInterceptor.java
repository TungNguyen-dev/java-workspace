package tungnn.tutor.java.tool.tcmbooktrans.service.pipeline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.infra.pipeline.StepInterceptor;

public final class StepReportInterceptor implements StepInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepReportInterceptor.class);

    private final StepRecorder recorder;

    public StepReportInterceptor(StepRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        if (!(step instanceof WorkflowPipelineStep runnerStep)) {
            next.proceed();
            return;
        }
        var state = ctx.require(TcmContextKeys.STATE);
        var cliName = runnerStep.step().cliName();
        LOGGER.info("[{}] {}", cliName, runnerStep.runner().description(state));
        ctx.remove(TcmContextKeys.OUTCOME);
        recorder.begin(cliName, runnerStep.step(), state.document());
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
