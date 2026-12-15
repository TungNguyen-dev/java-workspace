package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.chat.cache.CacheKeyUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.tcmbooktrans.core.markdown.TcmFormatPipelines;
import tungnn.tutor.java.tool.tcmbooktrans.util.QualityGateUtils;
import tungnn.tutor.java.tool.tcmbooktrans.util.StepDetailsUtils;

public final class FormatTranslationStep implements WorkflowStep {

    private final Supplier<TextChat> chat;
    private final AtomicInteger failures;

    public FormatTranslationStep(Supplier<TextChat> chat, AtomicInteger failures) {
        this.chat = chat;
        this.failures = failures;
    }

    @Override
    public Step step() {
        return Step.FORMAT_TRANSLATION;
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
        var refined = TcmFormatPipelines.formatTarget(chat.get(), state.skipped(), failures)
                .run(before);
        var file = state.write(step().outputName("md"), refined);
        var details = new ArrayList<String>();
        details.add("LLM failures: " + failures.get());
        StepDetailsUtils.skippedSince(state.skipped(), skippedFrom, details);
        return new StepOutcome(
                QualityGateUtils.formatTarget(before, refined, state.target(), failures.get(), state.gatePolicy()),
                refined,
                file,
                details);
    }

    @Override
    public Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.of(
                CacheKeyUtils.sha256(TcmFormatPipelines.formatTargetPrompts().toArray(String[]::new)));
    }

    @Override
    public Optional<StepSnapshot> snapshot() {
        return failures.get() > 0 ? Optional.empty() : Optional.of(StepSnapshot.EMPTY);
    }
}
