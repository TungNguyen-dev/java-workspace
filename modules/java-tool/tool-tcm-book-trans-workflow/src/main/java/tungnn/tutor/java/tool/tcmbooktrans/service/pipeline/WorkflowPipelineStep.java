package tungnn.tutor.java.tool.tcmbooktrans.service.pipeline;

import java.util.Objects;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.step.WorkflowStep;

public record WorkflowPipelineStep(WorkflowStep runner) implements PipelineStep {

    public WorkflowPipelineStep(WorkflowStep runner) {
        this.runner = Objects.requireNonNull(runner, "runner must not be null");
    }

    public Step step() {
        return runner.step();
    }

    @Override
    public String name() {
        return runner.step().cliName();
    }

    @Override
    public void execute(PipelineContext ctx) throws Exception {
        ctx.put(TcmContextKeys.OUTCOME, runner.run(ctx.require(TcmContextKeys.STATE)));
    }
}
