package tungnn.tutor.java.tool.doctrans.tcm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.TranslationEngine;
import tungnn.tutor.java.tool.doctrans.tcm.service.pipeline.StepRecorder;
import tungnn.tutor.java.tool.doctrans.tcm.service.report.StepStatus;

class StepSelectionTest {

    private static final TextChat CHAT = (system, user) -> user;

    private static StepChats chats(boolean claude) {
        return StepChats.of(step -> ConfiguredChat.of(CHAT, claude));
    }

    private static TcmTranslationRequest request(Set<StepId> steps) {
        return new TcmTranslationRequest(Path.of("book.md"), LanguageCode.VI, Path.of("out"), steps);
    }

    @Test
    void shouldKeepEveryStepWhenTheTranslationDoesNotUseClaude() {
        var steps = EnumSet.of(StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.REFINE_TRANSLATION);

        var selection = StepSelection.of(request(steps), chats(false));

        assertThat(selection.running()).isEqualTo(steps);
        assertThat(selection.dropped()).isEmpty();
        assertThat(selection.skipLines()).isEmpty();
    }

    @Test
    void shouldDropCleaningAndRefiningWhenTheClaudeSkillTranslates() {
        var steps = EnumSet.of(StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.REFINE_TRANSLATION, StepId.EXPORT_DOCX);
        var request = request(steps).withTranslationEngine(TranslationEngine.CLAUDE_SKILL);

        var selection = StepSelection.of(request, chats(false));

        assertThat(selection.dropped()).containsOnlyKeys(StepId.CORRECT_TEXT, StepId.REFINE_TRANSLATION);
        assertThat(selection.running()).containsExactlyInAnyOrder(StepId.TRANSLATE, StepId.EXPORT_DOCX);
        assertThat(selection.skipLines())
                .anyMatch(line -> line.startsWith("correct-text: "))
                .anyMatch(line -> line.startsWith("refine-translation: "));
        assertThat(selection.applyTo(request).steps()).isEqualTo(selection.running());
    }

    @Test
    void shouldDropOnlyTheRefiningWhenTheClaudeSessionTranslates() {
        var steps = EnumSet.of(StepId.CORRECT_TEXT, StepId.TRANSLATE, StepId.REFINE_TRANSLATION);
        var request = request(steps).withTranslationEngine(TranslationEngine.CLAUDE_SESSION);

        var selection = StepSelection.of(request, chats(false));

        assertThat(selection.dropped()).containsOnlyKeys(StepId.REFINE_TRANSLATION);
        assertThat(selection.dropped().get(StepId.REFINE_TRANSLATION)).contains("uses Claude");
    }

    @Test
    void shouldDropTheRefiningWhenTheTranslateStepUsesAClaudeChat() {
        var steps = EnumSet.of(StepId.REFINE_TRANSLATION, StepId.EXPORT_DOCX);

        var selection = StepSelection.of(request(steps), chats(true));

        assertThat(selection.dropped()).containsOnlyKeys(StepId.REFINE_TRANSLATION);
        assertThat(selection.running()).containsExactly(StepId.EXPORT_DOCX);
    }

    @Test
    void shouldRejectARequestWhereNothingIsLeftToRun() {
        var request = request(EnumSet.of(StepId.REFINE_TRANSLATION));

        assertThatThrownBy(() -> StepSelection.of(request, chats(true)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("refine-translation")
                .hasMessageContaining("nothing is left to run");
    }

    @Test
    void shouldReportTheDroppedStepsAsSkipped() {
        var steps = EnumSet.of(StepId.TRANSLATE, StepId.REFINE_TRANSLATION);
        var request = request(steps).withTranslationEngine(TranslationEngine.CLAUDE_SESSION);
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
