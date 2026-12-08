package tungnn.tutor.java.tool.doctrans.core.translator.text.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationContext;
import tungnn.tutor.java.tool.doctrans.core.TranslationProfile;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.text.TextTranslationResult;

class LlmTextTranslatorTest {

    private static TextTranslationRequest.Single request(String content) {
        var textUnit = new TextTranslationRequest.TextUnit("unit-1", content);
        return new TextTranslationRequest.Single(textUnit, LanguageCode.VI, null, null);
    }

    private static LlmClient llmClient() {
        var llmClient = mock(LlmClient.class);
        when(llmClient.provider()).thenReturn(LlmProvider.HUGGING_FACE);
        return llmClient;
    }

    private static LlmClient llmClientReturning(String content) {
        var llmClient = llmClient();
        when(llmClient.chat(anyString(), anyString())).thenReturn(content);
        return llmClient;
    }

    private static TextTranslationRequest.Batch batchRequest(String... contents) {
        var units = new java.util.ArrayList<TextTranslationRequest.TextUnit>();
        for (int i = 0; i < contents.length; i++) {
            units.add(new TextTranslationRequest.TextUnit("u" + i, contents[i]));
        }
        return new TextTranslationRequest.Batch(units, LanguageCode.VI, null, null);
    }

    private static String translationOf(TextTranslationResult.Single result) {
        return ((TextTranslationResult.Success) result).translatedText().translatedContent();
    }

    @Test
    void shouldTranslateSuccessfully() {
        var translator = new LlmTextTranslator(llmClientReturning("Thuốc này dùng để điều trị cao huyết áp."));

        var result = translator.translate(request("本品用于治疗高血压。"));

        assertThat(result).isInstanceOf(TextTranslationResult.Success.class);
        var translatedText = ((TextTranslationResult.Success) result).translatedText();
        assertThat(translatedText.id()).isEqualTo("unit-1");
        assertThat(translatedText.sourceContent()).isEqualTo("本品用于治疗高血压。");
        assertThat(translatedText.translatedContent()).isEqualTo("Thuốc này dùng để điều trị cao huyết áp.");
        assertThat(translatedText.targetLanguage()).isEqualTo(LanguageCode.VI);
    }

    @Test
    void shouldSendSystemPromptFromResource() {
        var llmClient = llmClientReturning("Xin chào");

        new LlmTextTranslator(llmClient).translate(request("Hello"));

        verify(llmClient).chat(contains("You are a professional translator"), anyString());
    }

    @Test
    void shouldShipDomainNeutralDefaultPrompts() {
        var prompts = LlmTextTranslator.Prompts.defaults();

        assertThat(prompts.single()).contains("textUnit", "targetLanguage", "translationGlossary");
        assertThat(prompts.batch()).contains("textUnits", "\"translation\"");
        assertThat(prompts.single() + prompts.batch()).doesNotContain("Đông y");
    }

    @Test
    void shouldAppendInstructionFilesInNameOrderThenInlineText(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("b.md"), "second rule");
        Files.writeString(dir.resolve("a.txt"), "first rule");
        Files.writeString(dir.resolve(".hidden.md"), "hidden rule");
        Files.writeString(dir.resolve("c.json"), "json rule");

        var prompts = LlmTextTranslator.Prompts.load(dir, "inline rule");

        var expected = "# Additional instructions\n\nfirst rule\n\nsecond rule\n\ninline rule";
        assertThat(prompts.single()).endsWith(expected);
        assertThat(prompts.batch()).endsWith(expected);
    }

    @Test
    void shouldKeepDefaultPromptsWithoutInstructions(@TempDir Path emptyDir) {
        assertThat(LlmTextTranslator.Prompts.load(null, " ")).isEqualTo(LlmTextTranslator.Prompts.defaults());
        assertThat(LlmTextTranslator.Prompts.load(emptyDir, null)).isEqualTo(LlmTextTranslator.Prompts.defaults());
    }

    @Test
    void shouldRejectMissingPromptDirectory(@TempDir Path dir) {
        assertThatThrownBy(() -> LlmTextTranslator.Prompts.load(dir.resolve("missing"), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prompt directory not found");
    }

    @Test
    void shouldStripThinkBlockAndCodeFence() {
        var translator =
                new LlmTextTranslator(llmClientReturning("<think>suy luận...</think>\n```text\nXin chào\n```"));

        var result = translator.translate(request("Hello"));

        var translatedText = ((TextTranslationResult.Success) result).translatedText();
        assertThat(translatedText.translatedContent()).isEqualTo("Xin chào");
    }

    @Test
    void shouldReturnFailureWhenModelCallThrows() {
        var llmClient = llmClient();
        when(llmClient.chat(anyString(), anyString())).thenThrow(new RuntimeException("HTTP 429"));

        var result = new LlmTextTranslator(llmClient).translate(request("Hello"));

        assertThat(result).isInstanceOf(TextTranslationResult.Failure.class);
        assertThat(((TextTranslationResult.Failure) result).error().message()).contains("429");
    }

    @Test
    void shouldReturnFailureWhenTranslationIsEmpty() {
        var translator = new LlmTextTranslator(llmClientReturning("   "));

        var result = translator.translate(request("Hello"));

        assertThat(result).isInstanceOf(TextTranslationResult.Failure.class);
    }

    @Test
    void shouldTranslateBatchWithSingleLlmCall() {
        var llmClient = llmClient();
        when(llmClient.chat(contains("ONE valid JSON array"), anyString()))
                .thenReturn("```json\n"
                        + "[{\"id\":\"1\",\"translation\":\"Một\"},{\"id\":\"2\",\"translation\":\"Hai\"}]\n"
                        + "```");

        var results = new LlmTextTranslator(llmClient).translateBatch(batchRequest("一", "二"));

        assertThat(results.results().stream().map(LlmTextTranslatorTest::translationOf))
                .containsExactly("Một", "Hai");
        verify(llmClient, times(1)).chat(anyString(), anyString());
    }

    @Test
    void shouldFallBackToSingleCallsWhenBatchJsonIsInvalid() {
        var llmClient = llmClient();
        when(llmClient.chat(contains("ONE valid JSON array"), anyString())).thenReturn("not json");
        when(llmClient.chat(contains("Return only the translation of"), anyString()))
                .thenReturn("Dịch đơn");

        var results = new LlmTextTranslator(llmClient).translateBatch(batchRequest("一", "二"));

        assertThat(results.results().stream().map(LlmTextTranslatorTest::translationOf))
                .containsExactly("Dịch đơn", "Dịch đơn");
    }

    @Test
    void shouldPutProfileInstructionsInTheSystemPromptOnly() {
        var llmClient =
                llmClientReturning("[{\"id\":\"1\",\"translation\":\"a\"},{\"id\":\"2\",\"translation\":\"b\"}]");
        var translator = new LlmTextTranslator(llmClient);
        var legal = TranslationContext.of(new TranslationProfile("adhoc", List.of("style-rule", "legal-rule")));
        var medical = TranslationContext.of(new TranslationProfile("adhoc", List.of("medical-rule")));
        var empty = TranslationContext.of(new TranslationProfile("adhoc", List.of()));
        var unit = new TextTranslationRequest.TextUnit("u", "Hello");

        translator.translate(new TextTranslationRequest.Single(unit, LanguageCode.VI, legal, null));
        translator.translate(new TextTranslationRequest.Single(unit, LanguageCode.VI, medical, null));
        translator.translateBatch(new TextTranslationRequest.Batch(List.of(unit, unit), LanguageCode.VI, legal, null));
        translator.translate(request("Hello"));
        translator.translate(new TextTranslationRequest.Single(unit, LanguageCode.VI, empty, null));

        var system = ArgumentCaptor.forClass(String.class);
        var user = ArgumentCaptor.forClass(String.class);
        verify(llmClient, times(5)).chat(system.capture(), user.capture());
        var prompts = LlmTextTranslator.Prompts.defaults();
        assertThat(system.getAllValues().get(0)).endsWith("style-rule\n\nlegal-rule");
        assertThat(system.getAllValues().get(4)).isEqualTo(prompts.single());
        assertThat(system.getAllValues().get(1)).endsWith("medical-rule").doesNotContain("legal-rule");
        assertThat(system.getAllValues().get(2)).startsWith(prompts.batch()).endsWith("legal-rule");
        assertThat(system.getAllValues().get(3)).isEqualTo(prompts.single());
        assertThat(user.getAllValues()).noneMatch(payload -> payload.contains("-rule") || payload.contains("adhoc"));
    }

    @Test
    void shouldRejectInvalidConcurrency() {
        assertThatThrownBy(() -> new LlmTextTranslator(llmClient(), 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void defaultConcurrencyShouldDependOnProvider() {
        assertThat(LlmTextTranslator.defaultConcurrency(LlmProvider.OLLAMA)).isEqualTo(1);
        assertThat(LlmTextTranslator.defaultConcurrency(LlmProvider.GOOGLE_GENAI))
                .isEqualTo(10);
        assertThat(LlmTextTranslator.defaultConcurrency(LlmProvider.DEEPSEEK)).isEqualTo(10);
    }
}
