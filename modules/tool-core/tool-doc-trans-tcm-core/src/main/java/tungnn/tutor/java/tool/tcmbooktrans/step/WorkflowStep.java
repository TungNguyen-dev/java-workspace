package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.util.Optional;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.pipeline.PipelineContext;
import tungnn.tutor.java.infra.pipeline.PipelineStep;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.CachedBlock;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.CachedStep;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.StepSnapshot;

public interface WorkflowStep extends PipelineStep {

    String ONLY_VI = "only available for the target language VI";

    Step step();

    @Override
    default String name() {
        return step().cliName();
    }

    @Override
    default void execute(PipelineContext ctx) throws Exception {
        ctx.put(TcmContextKeys.OUTCOME, run(ctx.require(TcmContextKeys.STATE)));
    }

    String description(PipelineState state);

    default void prepare() {}

    default boolean selected(PipelineState state) {
        return state.runs(step()) || !step().selectable();
    }

    default Optional<String> skipReason(PipelineState state) {
        return Optional.empty();
    }

    StepOutcome run(PipelineState state) throws IOException;

    default Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.empty();
    }

    default Optional<String> modelKey() {
        return Optional.empty();
    }

    default Optional<StepSnapshot> snapshot() {
        return Optional.of(StepSnapshot.EMPTY);
    }

    default StepOutcome replay(PipelineState state, CachedStep cached) throws IOException {
        var document = new MarkdownDocument(
                cached.blocks().stream().map(CachedBlock::toBlock).toList());
        var file = state.write(step().outputName("md"), document);
        state.skipped().addAll(cached.skipped());
        return new StepOutcome(cached.gate(), document, file, cached.details());
    }
}
