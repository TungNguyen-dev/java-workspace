package tungnn.tutor.java.tool.tcmbooktrans.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;
import tungnn.tutor.java.tool.tcmbooktrans.llm.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.service.pipeline.StepRecorder;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.StepStatus;

class StepSelectionTest {

    private static final TextChat CHAT = (system, user) -> user;

    private static StepChats chats(boolean claude) {
        return StepChats.of(step -> ConfiguredChat.of(CHAT, claude));
    }

    private static TcmBookTranslationRequest request(Set<Step> steps) {
        return new TcmBookTranslationRequest(Path.of("book.md"), LanguageCode.VI, Path.of("out"), steps);
    }

    @Test
    void shouldKeepEveryStepWhenTheTranslationDoesNotUseClaude() {
        var steps = EnumSet.of(Step.CLEAN_MARKDOWN, Step.TRANSLATE_SEGMENTS, Step.REFINE_TRANSLATION);

        var selection = StepSelection.of(request(steps), chats(false));

        assertThat(selection.running()).isEqualTo(steps);
        assertThat(selection.dropped()).isEmpty();
        assertThat(selection.skipLines()).isEmpty();
    }

    @Test
    void shouldDropCleaningAndRefiningWhenTheClaudeSkillTranslates() {
        var steps = EnumSet.of(
                Step.CLEAN_MARKDOWN, Step.TRANSLATE_SEGMENTS, Step.REFINE_TRANSLATION, Step.CONVERT_FROM_MARKDOWN);
        var request = request(steps).withTranslateEngine(TranslateEngine.CLAUDE_SKILL);

        var selection = StepSelection.of(request, chats(false));

        assertThat(selection.dropped()).containsOnlyKeys(Step.CLEAN_MARKDOWN, Step.REFINE_TRANSLATION);
        assertThat(selection.running())
                .containsExactlyInAnyOrder(Step.TRANSLATE_SEGMENTS, Step.CONVERT_FROM_MARKDOWN);
        assertThat(selection.skipLines())
                .anyMatch(line -> line.startsWith("clean-markdown: "))
                .anyMatch(line -> line.startsWith("refine-translation: "));
        assertThat(selection.applyTo(request).steps()).isEqualTo(selection.running());
    }

    @Test
    void shouldDropOnlyTheRefiningWhenTheClaudeSessionTranslates() {
        var steps = EnumSet.of(Step.CLEAN_MARKDOWN, Step.TRANSLATE_SEGMENTS, Step.REFINE_TRANSLATION);
        var request = request(steps).withTranslateEngine(TranslateEngine.CLAUDE_SESSION);

        var selection = StepSelection.of(request, chats(false));

        assertThat(selection.dropped()).containsOnlyKeys(Step.REFINE_TRANSLATION);
        assertThat(selection.dropped().get(Step.REFINE_TRANSLATION)).contains("uses Claude");
    }

    @Test
    void shouldDropTheRefiningWhenTheTranslateStepUsesAClaudeChat() {
        var steps = EnumSet.of(Step.REFINE_TRANSLATION, Step.CONVERT_FROM_MARKDOWN);

        var selection = StepSelection.of(request(steps), chats(true));

        assertThat(selection.dropped()).containsOnlyKeys(Step.REFINE_TRANSLATION);
        assertThat(selection.running()).containsExactly(Step.CONVERT_FROM_MARKDOWN);
    }

    @Test
    void shouldRejectARequestWhereNothingIsLeftToRun() {
        var request = request(EnumSet.of(Step.REFINE_TRANSLATION));

        assertThatThrownBy(() -> StepSelection.of(request, chats(true)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("refine-translation")
                .hasMessageContaining("nothing is left to run");
    }

    @Test
    void shouldReportTheDroppedStepsAsSkipped() {
        var steps = EnumSet.of(Step.TRANSLATE_SEGMENTS, Step.REFINE_TRANSLATION);
        var request = request(steps).withTranslateEngine(TranslateEngine.CLAUDE_SESSION);
        var selection = StepSelection.of(request, chats(false));
        var recorder = new StepRecorder(chats(false));

        selection.recordSkips(recorder);

        var reports = recorder.build(selection.running());
        assertThat(reports)
                .filteredOn(report -> report.name().equals("refine-translation"))
                .singleElement()
                .satisfies(report -> assertThat(report.status()).isEqualTo(StepStatus.SKIPPED));
    }
}
