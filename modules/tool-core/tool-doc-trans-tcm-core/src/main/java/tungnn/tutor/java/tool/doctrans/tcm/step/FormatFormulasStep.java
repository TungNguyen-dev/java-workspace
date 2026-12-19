package tungnn.tutor.java.tool.doctrans.tcm.step;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.advisor.cache.CacheKeyUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.doctrans.tcm.core.markdown.FormatPipelineUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.doctrans.tcm.util.StepDetailsUtils;

public final class FormatFormulasStep implements WorkflowStep {

    private final Supplier<TextChat> chat;
    private final AtomicInteger failures;

    public FormatFormulasStep(Supplier<TextChat> chat, AtomicInteger failures) {
        this.chat = chat;
        this.failures = failures;
    }

    @Override
    public StepId step() {
        return StepId.FORMAT_FORMULAS;
    }

    @Override
    public String description(PipelineState state) {
        return "Formatting sections with an LLM";
    }

    @Override
    public Optional<String> skipReason(PipelineState state) {
        return state.target() == LanguageCode.VI ? Optional.empty() : Optional.of(ONLY_VI);
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        var skippedFrom = state.skipped().size();
        var refined = FormatPipelineUtils.formatFormulas(chat.get(), state.skipped(), failures)
                .run(before);
        var file = state.write(step().outputName("md"), refined);
        var details = new ArrayList<String>();
        details.add("LLM failures: " + failures.get());
        StepDetailsUtils.skippedSince(state.skipped(), skippedFrom, details);
        return new StepOutcome(
                QualityGateUtils.formatFormulas(before, refined, state.target(), failures.get(), state.gatePolicy()),
                refined,
                file,
                details);
    }

    @Override
    public Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.of(
                CacheKeyUtils.sha256(FormatPipelineUtils.formatFormulasPrompts().toArray(String[]::new)));
    }

    @Override
    public Optional<StepSnapshot> snapshot() {
        return failures.get() > 0 ? Optional.empty() : Optional.of(StepSnapshot.EMPTY);
    }
}
