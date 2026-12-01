package tungnn.tutor.java.tool.meddoc.core.step;

import java.io.IOException;
import java.util.Optional;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.meddoc.core.Step;
import tungnn.tutor.java.tool.meddoc.core.cache.CachedBlock;
import tungnn.tutor.java.tool.meddoc.core.cache.CachedStep;
import tungnn.tutor.java.tool.meddoc.core.cache.StepSnapshot;

public interface StepRunner {

    String ONLY_VI = "only available for the target language VI";

    Step step();

    String description(PipelineState state);

    default Optional<String> skipReason(PipelineState state) {
        return Optional.empty();
    }

    StepOutcome run(PipelineState state) throws IOException;

    // Everything besides the input document and the model that shapes the output; empty = never cached
    default Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.empty();
    }

    // Read after a run; empty = the result is incomplete and must be produced again next time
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
