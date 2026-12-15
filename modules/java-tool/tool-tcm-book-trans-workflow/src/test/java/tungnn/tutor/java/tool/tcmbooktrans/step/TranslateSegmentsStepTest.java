package tungnn.tutor.java.tool.tcmbooktrans.step;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GatePolicy;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.ClaudeSkillTranslator;

class TranslateSegmentsStepTest {

    @TempDir
    Path dir;

    @Test
    void shouldRecordTheSpentCostAndRethrowTheCliFailure() {
        var failure =
                new ClaudeCliFailure("turn limit", new ClaudeCliResult("partial", "max_turns", 0.5, 1, 2, 0, 0, 0));
        var translator = new ClaudeSkillTranslator(
                (skillName, prompt, system, workDir) -> {
                    throw failure;
                },
                "my-skill",
                null,
                "model");
        var usage = new AtomicReference<String>();
        var runner = new TranslateSegmentsStep(
                TranslationService.withoutTextTranslator(),
                () -> translator,
                new AtomicReference<>(TranslationStats.NONE),
                usage);
        var state = new PipelineState(
                dir,
                "book",
                LanguageCode.VI,
                EnumSet.of(Step.TRANSLATE_SEGMENTS),
                GatePolicy.defaults(),
                new ArrayList<>());
        state.revertTo(MarkdownDocumentUtils.parse("# title"), null);

        assertThatThrownBy(() -> runner.run(state)).isSameAs(failure);
        assertThat(usage.get()).contains("cost $0.5000");
    }

    @Test
    void shouldKeepTheListsOfTheSkillOutput() throws IOException {
        var markdown = "1. a\n2. b\n3. c\n";
        var translator = new ClaudeSkillTranslator(
                (skillName, prompt, system, workDir) -> {
                    try {
                        Files.writeString(workDir.resolve("translated.md"), markdown);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    return new ClaudeCliResult("done", "end_turn", 0.1, 1, 2, 0, 0, 0);
                },
                "my-skill",
                null,
                "model");
        var runner = new TranslateSegmentsStep(
                TranslationService.withoutTextTranslator(),
                () -> translator,
                new AtomicReference<>(TranslationStats.NONE),
                new AtomicReference<>());
        var state = new PipelineState(
                dir,
                "book",
                LanguageCode.EN,
                EnumSet.of(Step.TRANSLATE_SEGMENTS),
                GatePolicy.defaults(),
                new ArrayList<>());
        state.revertTo(MarkdownDocumentUtils.parse(markdown), null);

        var outcome = runner.run(state);

        assertThat(outcome.document()).isEqualTo(MarkdownDocumentUtils.parse(markdown));
    }
}
