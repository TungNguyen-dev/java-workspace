package tungnn.tutor.java.tool.tcmbooktrans.service.pipeline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.infra.pipeline.StepInterceptor;
import tungnn.tutor.java.tool.tcmbooktrans.step.TcmContextKeys;
import tungnn.tutor.java.tool.tcmbooktrans.step.WorkflowStep;

public final class CheckpointInterceptor implements StepInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(CheckpointInterceptor.class);

    private final StepCaching caching;
    private final StepRecorder recorder;

    public CheckpointInterceptor(StepCaching caching, StepRecorder recorder) {
        this.caching = caching;
        this.recorder = recorder;
    }

    @Override
    public void around(PipelineStep step, PipelineContext ctx, Invocation next) throws Exception {
        if (!(step instanceof WorkflowStep runner)) {
            next.proceed();
            return;
        }
        var state = ctx.require(TcmContextKeys.STATE);
        var key = caching.keyOf(runner, state);
        var cached = key.flatMap(k -> caching.find(runner.step(), k));
        if (cached.isPresent()) {
            LOGGER.info("[{}] Reusing the cached output", runner.step().cliName());
            ctx.put(TcmContextKeys.OUTCOME, runner.replay(state, cached.get()));
            recorder.cacheHit();
            return;
        }
        var skippedFrom = state.skipped().size();
        next.proceed();
        if (key.isPresent()) {
            caching.save(runner, state, key.get(), ctx.require(TcmContextKeys.OUTCOME), skippedFrom);
        }
    }
}
