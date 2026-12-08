package tungnn.tutor.java.tool.meddoc.core.step;

import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;
import tungnn.tutor.java.tool.meddoc.core.Step;
import tungnn.tutor.java.tool.meddoc.core.cache.CachedStep;
import tungnn.tutor.java.tool.meddoc.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.meddoc.core.format.MedFormatPipelines;
import tungnn.tutor.java.tool.meddoc.core.quality.QualityGateUtils;
import tungnn.tutor.java.tool.meddoc.core.translate.ClaudeSkillTranslator;

public final class ClaudeSkillTranslateStepRunner implements StepRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeSkillTranslateStepRunner.class);
    private static final String WORK_DIR = "claude-skill";
    private static final String SKILL_REPORT = "claude_skill_report.md";
    private static final String USAGE_PREFIX = "Claude CLI: ";
    private static final String REPORT_PREFIX = "Skill report: ";

    private final ClaudeSkillTranslator translator;
    private final AtomicReference<String> usage;

    public ClaudeSkillTranslateStepRunner(ClaudeSkillTranslator translator, AtomicReference<String> usage) {
        this.translator = translator;
        this.usage = usage;
    }

    @Override
    public Step step() {
        return Step.TRANSLATE;
    }

    @Override
    public String description(PipelineState state) {
        return "Translating to " + state.target().languageName() + " with the Claude CLI skill";
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var before = state.document();
        state.setSourceForCheck(before);
        ClaudeSkillTranslator.Translation translation;
        try {
            translation = translator.translate(before, state.target(), state.runDir().resolve(WORK_DIR));
        } catch (ClaudeCliFailure e) {
            // a run stopped by the turn limit or truncated has still been paid for
            recordUsage(describe(e.partialResult()));
            throw e;
        }
        var spent = describe(translation.cli());
        recordUsage(spent);
        state.writeArtifact(SKILL_REPORT, translation.cli().text());
        var translated = translation.document();
        var finish = state.target() == LanguageCode.VI && state.chineseSource() != null;
        // The gate runs on the raw translation: the finishing pass adds blocks and would skew the block ratio.
        var gate = QualityGateUtils.translate(
                before, translated, state.target(), 0, List.of(), finish, state.gatePolicy());
        var details = new ArrayList<String>();
        details.add(USAGE_PREFIX + spent);
        details.add(REPORT_PREFIX + SKILL_REPORT);
        var denials = translation.cli().permissionDenials();
        if (denials > 0) {
            LOGGER.warn("[{}] The Claude CLI denied {} tool calls", step().cliName(), denials);
            details.add(USAGE_PREFIX + denials + " tool calls were denied, check the translation for gaps");
        }
        var result = translated;
        if (finish) {
            var skippedFrom = state.skipped().size();
            result = MedFormatPipelines.finishTarget(state.skipped(), state.chineseSource())
                    .run(translated);
            StepDetailsUtils.skippedSince(state.skipped(), skippedFrom, details);
        }
        var file = state.write(step().outputName("md"), result);
        return new StepOutcome(gate, result, file, details);
    }

    @Override
    public Optional<String> cacheFingerprint(PipelineState state) {
        return Optional.of(translator.cacheKey(state.target(), state.chineseSource()));
    }

    @Override
    public Optional<String> modelKey() {
        return Optional.of(translator.modelKey());
    }

    @Override
    public StepOutcome replay(PipelineState state, CachedStep cached) throws IOException {
        state.setSourceForCheck(state.document());
        var outcome = StepRunner.super.replay(state, cached);
        // the cost and the skill report belong to the run that filled the cache, not to this one
        var details = outcome.details().stream()
                .filter(line -> !line.startsWith(USAGE_PREFIX) && !line.startsWith(REPORT_PREFIX))
                .toList();
        return new StepOutcome(outcome.gate(), outcome.document(), outcome.output(), details);
    }

    private void recordUsage(String spent) {
        usage.set(step().cliName() + " (Claude skill): " + spent);
    }

    private static String describe(ClaudeCliResult cli) {
        var cost = cli.costUsd() == null ? "unknown" : String.format(Locale.ROOT, "$%.4f", cli.costUsd());
        return "cost %s, in %d / out %d tokens"
                .formatted(
                        cost,
                        cli.inputTokens() + cli.cacheReadTokens() + cli.cacheCreationTokens(),
                        cli.outputTokens());
    }
}
