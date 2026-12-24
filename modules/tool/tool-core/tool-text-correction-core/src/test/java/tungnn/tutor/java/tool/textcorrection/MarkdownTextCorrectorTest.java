package tungnn.tutor.java.tool.textcorrection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.CodeBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Paragraph;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;

class MarkdownTextCorrectorTest {

    @Test
    void shouldCorrectOnlyHeadingsAndParagraphsAndSendDuplicatesOnce() {
        var sent = new ArrayList<String>();
        TextChat chat = (system, user) -> {
            sent.add(user);
            return user.replace("teh", "the");
        };
        var code = new CodeBlock("java", "teh code");
        var doc = new MarkdownDocument(List.of(new Heading(2, "teh title"), new Paragraph("teh title"), code));

        var result = new MarkdownTextCorrector(chat, CorrectionProfile.EN_SPELLING, 1).correct(doc);

        assertThat(sent).containsExactly("teh title");
        assertThat(result.document().blocks())
                .containsExactly(new Heading(2, "the title"), new Paragraph("the title"), code);
        assertThat(result.fixes()).extracting(CorrectionFix::blockIndex).containsExactly(0, 1);
        assertThat(result.checkedTexts()).isEqualTo(1);
        assertThat(result.failedTexts()).isZero();
    }

    @Test
    void shouldKeepTheOriginalAndCountTheFailure() {
        TextChat chat = (system, user) -> {
            throw new IllegalStateException("boom");
        };
        var doc = new MarkdownDocument(List.of(new Paragraph("teh")));

        var result = new MarkdownTextCorrector(chat, CorrectionProfile.EN_SPELLING, 1).correct(doc);

        assertThat(result.document().blocks()).containsExactly(new Paragraph("teh"));
        assertThat(result.fixes()).isEmpty();
        assertThat(result.failedTexts()).isEqualTo(1);
        assertThat(result.firstError()).isEqualTo("boom");
    }

    @Test
    void shouldShipAPromptForEveryProfile() {
        for (var profile : CorrectionProfile.values()) {
            var result = new MarkdownTextCorrector((system, user) -> system, profile, 1)
                    .correct(new MarkdownDocument(List.of(new Paragraph("text"))));

            assertThat(result.fixes()).as(profile.name()).hasSize(1);
        }
    }

    @Test
    void shouldLeaveEverythingButTheCorrectedTextAsWritten() {
        var source = "## teh title ##\n\n"
                + "1. teh first\n\n"
                + "5. teh fifth\n\n"
                + "   second part\n\n"
                + "teh line\n"
                + "teh next\n\n\n"
                + "- teh bullet\n";

        var correction = new MarkdownTextCorrector(
                        (system, user) -> user.replace("teh", "the"), CorrectionProfile.EN_SPELLING, 1)
                .correctSource(source);

        assertThat(correction.markdown())
                .isEqualTo("## the title ##\n\n"
                        + "1. teh first\n\n"
                        + "5. teh fifth\n\n"
                        + "   second part\n\n"
                        + "the line\n"
                        + "the next\n\n\n"
                        + "- the bullet\n");
    }

    @Test
    void shouldReturnTheSourceUnchangedWhenNothingIsFixed() {
        var source = "Title\n=====\n\n  indented text\r\n\r\n> quote\r\n\n| a |\n| - |\n| 1 |\n";

        var correction = new MarkdownTextCorrector((system, user) -> user, CorrectionProfile.EN_SPELLING, 1)
                .correctSource(source);

        assertThat(correction.markdown()).isEqualTo(source);
    }

    @Test
    void shouldCountAnAnswerThatCleansToNothingAsAFailure() {
        var result = new MarkdownTextCorrector(
                        (system, user) -> "<think>out of tokens", CorrectionProfile.EN_SPELLING, 1)
                .correct(new MarkdownDocument(List.of(new Paragraph("teh"))));

        assertThat(result.document().blocks()).containsExactly(new Paragraph("teh"));
        assertThat(result.failedTexts()).isEqualTo(1);
    }
}
