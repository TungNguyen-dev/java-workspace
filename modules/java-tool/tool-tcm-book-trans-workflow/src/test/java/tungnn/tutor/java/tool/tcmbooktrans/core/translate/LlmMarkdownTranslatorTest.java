package tungnn.tutor.java.tool.tcmbooktrans.core.translate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.chat.cache.CacheKeyUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Paragraph;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.ai.chat.TextChat;

class LlmMarkdownTranslatorTest {

    private static MarkdownDocument doc(MarkdownBlock... blocks) {
        return new MarkdownDocument(List.of(blocks));
    }

    @Test
    void shouldSendOneCallPerSectionAndKeepTheOrder() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString()))
                .thenAnswer(i -> ((String) i.getArgument(1)).replace("甲", "A").replace("乙", "B"));
        var translator = new LlmMarkdownTranslator(llm);
        var source = doc(
                new Heading(1, "章"),
                new Paragraph("导言"),
                new Heading(3, "甲方"),
                new Heading(4, "组成"),
                new Paragraph("甲药"),
                new Heading(3, "乙方"),
                new Paragraph("乙药"));

        var result = translator.translate(source, LanguageCode.VI);

        verify(llm, times(3)).chat(anyString(), anyString());
        assertThat(result.document().blocks())
                .containsExactly(
                        new Heading(1, "章"),
                        new Paragraph("导言"),
                        new Heading(3, "A方"),
                        new Heading(4, "组成"),
                        new Paragraph("A药"),
                        new Heading(3, "B方"),
                        new Paragraph("B药"));
        assertThat(result.stats().translated()).isEqualTo(3);
        assertThat(result.stats().failed()).isZero();
    }

    @Test
    void shouldSplitALongSectionBetweenBlocks() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> i.getArgument(1));
        var translator = new LlmMarkdownTranslator(llm, 1, 20);
        var source = doc(new Heading(2, "节"), new Paragraph("一二三四五六七八九十"), new Paragraph("甲乙丙丁戊己庚辛壬癸"));

        var result = translator.translate(source, LanguageCode.VI);

        verify(llm, times(2)).chat(anyString(), anyString());
        assertThat(result.document().blocks()).containsExactlyElementsOf(source.blocks());
    }

    @Test
    void shouldTranslateAWholePrescriptionInOneCall() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> i.getArgument(1));
        var translator = new LlmMarkdownTranslator(llm, 1, 20);
        var source = doc(
                new Heading(3, "白虎汤"),
                new Heading(4, "组成"),
                new Paragraph("石膏一斤知母六两甘草二两"),
                new Heading(4, "用法"),
                new Paragraph("上四味以水一斗煮米熟汤成"));

        var result = translator.translate(source, LanguageCode.VI);

        var sent = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(llm, times(1)).chat(anyString(), sent.capture());
        assertThat(sent.getValue()).contains("白虎汤", "组成", "用法");
        assertThat(result.document().blocks()).containsExactlyElementsOf(source.blocks());
    }

    @Test
    void shouldSplitAnOversizedPrescriptionAtSubHeadings() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> i.getArgument(1));
        var translator = new LlmMarkdownTranslator(llm, 1, 4000, 25);
        var source = doc(
                new Heading(3, "白虎汤"),
                new Heading(4, "组成"),
                new Paragraph("石膏一斤知母六两甘草二两"),
                new Heading(4, "用法"),
                new Paragraph("上四味以水一斗煮米熟汤成"),
                new Heading(4, "功用"),
                new Paragraph("清热生津"));

        var result = translator.translate(source, LanguageCode.VI);

        var sent = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(llm, times(3)).chat(anyString(), sent.capture());
        assertThat(sent.getAllValues()).allSatisfy(text -> assertThat(text).matches("(?s)^#{3,4} .*"));
        assertThat(result.document().blocks()).containsExactlyElementsOf(source.blocks());
    }

    @Test
    void shouldSendAnOversizedSubSectionWhole() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> i.getArgument(1));
        var translator = new LlmMarkdownTranslator(llm, 1, 4000, 10);
        var source = doc(
                new Heading(3, "白虎汤"),
                new Heading(4, "方解"),
                new Paragraph("石膏一斤知母六两甘草二两粳米六合"),
                new Paragraph("上四味以水一斗煮米熟汤成"));

        var result = translator.translate(source, LanguageCode.VI);

        verify(llm, times(1)).chat(anyString(), anyString());
        assertThat(result.document().blocks()).containsExactlyElementsOf(source.blocks());
    }

    @Test
    void shouldKeepTheOriginalSectionWhenTheCallFailsOrIsEmpty() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> {
            String text = i.getArgument(1);
            if (text.contains("甲")) {
                throw new IllegalStateException("boom");
            }
            return "  ";
        });
        var translator = new LlmMarkdownTranslator(llm, 1, 4000);
        var source = doc(new Heading(3, "甲方"), new Paragraph("甲药"), new Heading(3, "乙方"), new Paragraph("乙药"));

        var result = translator.translate(source, LanguageCode.VI);

        assertThat(result.document().blocks()).containsExactlyElementsOf(source.blocks());
        assertThat(result.stats().failed()).isEqualTo(2);
        assertThat(result.stats().translated()).isZero();
        assertThat(result.stats().firstError()).isNotBlank();
    }

    @Test
    void shouldWarnWhenTheHeadingLevelsChange() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenReturn("## A方\n\nA药");
        var translator = new LlmMarkdownTranslator(llm);

        var result = translator.translate(doc(new Heading(3, "甲方"), new Paragraph("甲药")), LanguageCode.VI);

        assertThat(result.document().blocks()).containsExactly(new Heading(2, "A方"), new Paragraph("A药"));
        assertThat(result.stats().warnings()).singleElement().asString().contains("heading levels changed");
    }

    @Test
    void shouldReturnListNumbersAsPlainParagraphs() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenReturn("1. Chứng thiếu dương\n\n2、Hàn nhiệt");
        var translator = new LlmMarkdownTranslator(llm);

        var result = translator.translate(doc(new Paragraph("1、伤寒少阳证"), new Paragraph("2、往来寒热")), LanguageCode.VI);

        assertThat(result.document().blocks())
                .containsExactly(new Paragraph("1. Chứng thiếu dương"), new Paragraph("2. Hàn nhiệt"));
    }

    @Test
    void shouldEditWithTheEditPromptAndKeepTheOrder() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString()))
                .thenAnswer(i -> ((String) i.getArgument(1)).replace("cho nên", "vì vậy"));
        var polisher = new LlmMarkdownPolisher(llm);
        var source = doc(new Heading(3, "Bạch hổ thang"), new Paragraph("Nhiệt thịnh cho nên khát nước."));

        var result = polisher.polish(source);

        assertThat(result.document().blocks())
                .containsExactly(new Heading(3, "Bạch hổ thang"), new Paragraph("Nhiệt thịnh vì vậy khát nước."));
        assertThat(result.stats().translated()).isEqualTo(1);
        verify(llm)
                .chat(
                        org.mockito.ArgumentMatchers.argThat(
                                p -> p.contains("biên tập viên") && !p.contains("{targetLanguage}")),
                        anyString());
    }

    @Test
    void shouldKeepTheTranslatedSectionWhenTheEditFails() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenThrow(new IllegalStateException("boom"));
        var polisher = new LlmMarkdownPolisher(llm);
        var source = doc(new Heading(3, "Bạch hổ thang"), new Paragraph("Nhiệt thịnh."));

        var result = polisher.polish(source);

        assertThat(result.document().blocks()).containsExactlyElementsOf(source.blocks());
        assertThat(result.stats().failed()).isEqualTo(1);
    }

    @Test
    void shouldKeepTheStepCacheKeysOfEarlierRuns() {
        var llm = mock(TextChat.class);
        var source = doc(new Paragraph("甲药"));
        var translator = new LlmMarkdownTranslator(llm);
        var prompt = translator.translationPrompt(LanguageCode.VI);

        assertThat(translator.cacheKey(LanguageCode.VI, null, source))
                .isEqualTo(CacheKeyUtils.sha256(prompt, "VI", "null", source.toMarkdown()));
        assertThat(LlmMarkdownTranslator.session(llm, "claude-session|opus|high")
                        .cacheKey(LanguageCode.VI, null, null))
                .isEqualTo(CacheKeyUtils.sha256(prompt, "VI", "null", null, "claude-session|opus|high"));
    }

    @Test
    void shouldPutTheTargetLanguageInTheSystemPrompt() {
        var llm = mock(TextChat.class);
        when(llm.chat(anyString(), anyString())).thenAnswer(i -> i.getArgument(1));
        var translator = new LlmMarkdownTranslator(llm);

        translator.translate(doc(new Paragraph("甲药")), LanguageCode.EN);

        verify(llm)
                .chat(
                        org.mockito.ArgumentMatchers.argThat(
                                p -> p.contains("English") && !p.contains("{targetLanguage}")),
                        anyString());
    }

    @Test
    void shouldTranslateThroughAnyMarkdownChat() {
        var translator = LlmMarkdownTranslator.of((system, user) -> user.replace("甲", "A"), 1);

        var result = translator.translate(doc(new Heading(1, "章"), new Paragraph("甲药")), LanguageCode.VI);

        assertThat(result.document().blocks()).containsExactly(new Heading(1, "章"), new Paragraph("A药"));
        assertThat(result.stats().translated()).isEqualTo(1);
    }

    @Test
    void shouldSendTheSectionsOneByOneInOrderWithTheSameSystemPromptInSessionMode() {
        var systems = new java.util.ArrayList<String>();
        var users = new java.util.ArrayList<String>();
        TextChat llm = (system, user) -> {
            systems.add(system);
            users.add(user);
            return user.contains("甲") ? "A" : "B";
        };
        var translator = LlmMarkdownTranslator.session(llm);
        var source = doc(new Heading(3, "甲方"), new Paragraph("甲药"), new Heading(3, "乙方"), new Paragraph("乙药"));

        var result = translator.translate(source, LanguageCode.VI);

        assertThat(systems).hasSize(2).containsOnly(systems.get(0));
        assertThat(users.get(0)).contains("甲方").doesNotContain("乙方");
        assertThat(users.get(1)).contains("乙方");
        assertThat(users).allSatisfy(user -> assertThat(user).contains("Translate only the section below"));
        assertThat(result.document().blocks()).hasSize(2);
        assertThat(result.stats().translated()).isEqualTo(2);
    }

    @Test
    void shouldTranslateTheSourceFileIntoTheRequestedPath(@TempDir Path dir)
            throws IOException {
        var source = Files.writeString(dir.resolve("source.md"), "1. 甲\n\n# 丙\n\n1. 乙\n");
        var output = dir.resolve("translated.md");
        var translator = new LlmMarkdownTranslator((system, user) -> user);

        var result = translator.translate(new DocumentTranslationRequest.Single(
                new DocumentTranslationRequest.DocumentSource(source), LanguageCode.VI, null, null, output));

        assertThat(result).isInstanceOf(DocumentTranslationResult.Success.class);
        assertThat(output).content().contains("1. 甲", "# 丙", "1. 乙");
    }
}
