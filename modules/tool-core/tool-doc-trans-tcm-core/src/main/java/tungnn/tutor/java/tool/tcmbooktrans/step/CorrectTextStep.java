package tungnn.tutor.java.tool.tcmbooktrans.step;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import tungnn.tutor.java.ai.chat.cache.CacheKeyUtils;
import tungnn.tutor.java.core.lib.io.resource.ResourceUtils;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.CachedStep;
import tungnn.tutor.java.tool.tcmbooktrans.core.cache.StepSnapshot;
import tungnn.tutor.java.tool.tcmbooktrans.core.markdown.OcrCleanup;
import tungnn.tutor.java.tool.tcmbooktrans.util.QualityGateUtils;
import tungnn.tutor.java.tool.textcorrection.CorrectionProfile;
import tungnn.tutor.java.tool.textcorrection.CorrectionResult;

public final class CorrectTextStep implements WorkflowStep {

    private final Path source;
    private final Supplier<OcrCleanup> cleanup;
    private CorrectionResult result;

    public CorrectTextStep(Path source, Supplier<OcrCleanup> cleanup) {
        this.source = source;
        this.cleanup = cleanup;
    }

    @Override
    public Step step() {
        return Step.CORRECT_TEXT;
    }

    @Override
    public boolean selected(PipelineState state) {
        // the source must be read even when the correction itself is switched off or dropped
        return true;
    }

    @Override
    public String description(PipelineState state) {
        return state.runs(Step.CORRECT_TEXT)
                ? "Reading " + source.getFileName() + " and correcting OCR and spelling errors"
                : "Reading " + source.getFileName();
    }

    @Override
    public StepOutcome run(PipelineState state) throws IOException {
        var doc = SourceMarkdownUtils.toMarkdown(source);
        var details = new ArrayList<String>();
        details.add("Source: " + source.getFileName());
        var loaded = QualityGateUtils.load(doc, state.needsChinese(), state.gatePolicy());
        if (!loaded.passed() || !state.runs(Step.CORRECT_TEXT)) {
            if (loaded.passed()) {
                details.add(
                        state.claudeSkill()
                                ? "Text correction: skipped, the Claude skill repairs the OCR errors"
                                : "Text correction: off");
            }
            var file = state.write(step().outputName("md"), doc);
            return new StepOutcome(loaded, doc, file, details);
        }
        result = cleanup.get().clean(doc);
        state.setFixes(result.fixes());
        var file = state.write(step().outputName("md"), result.document());
        details.add("Corrected blocks: " + result.fixes().size());
        return new StepOutcome(
                QualityGateUtils.textCorrect(doc, state.document(), state.gatePolicy()),
                state.document(),
                file,
                details);
    }

    @Override
    public Optional<String> cacheFingerprint(PipelineState state) {
        if (!state.runs(Step.CORRECT_TEXT)) {
            return Optional.empty();
        }
        // the step input is the source file itself: no document exists yet when the key is computed
        return Optional.of(CacheKeyUtils.sha256(
                ResourceUtils.getResourceAsString(CorrectionProfile.ZH_OCR.promptResource()),
                source.getFileName().toString().toLowerCase(Locale.ROOT),
                digestOf(source)));
    }

    private static String digestOf(Path file) {
        try (var in = new DigestInputStream(Files.newInputStream(file), MessageDigest.getInstance("SHA-256"))) {
            in.transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(in.getMessageDigest().digest());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    @Override
    public Optional<StepSnapshot> snapshot() {
        if (result == null) {
            return Optional.of(StepSnapshot.EMPTY);
        }
        return result.failedTexts() > 0 ? Optional.empty() : Optional.of(new StepSnapshot(0, result.fixes()));
    }

    @Override
    public StepOutcome replay(PipelineState state, CachedStep cached) throws IOException {
        state.setFixes(cached.fixes());
        return WorkflowStep.super.replay(state, cached);
    }
}
