package tungnn.tutor.java.tool.hub.plugin.doctrans;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentFormat;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.llm.LlmChoice;

class TranslatorFactoryTest {

    private static final LlmChoice SKILL =
            LlmChoice.of(new LlmSettings(LlmProvider.CLAUDE_SKILL, LlmModel.CLAUDE_OPUS_5_5));

    @TempDir
    Path dir;

    @Test
    void shouldKeepTheSkillOutOfTheTextProviders() {
        var factory = new TranslatorFactory(dir);

        assertThatCode(() -> factory.defaultProvider(true)).doesNotThrowAnyException();
        assertThatThrownBy(() -> factory.create(SKILL))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("whole documents only");
    }

    @Test
    void shouldCreateADocumentTranslatorOnlyForTheSkillProvider() throws ToolException {
        var factory = new TranslatorFactory(dir);

        assertThat(factory.documentTranslator(SKILL, null, DocumentFormat.MARKDOWN))
                .isPresent();
        assertThat(factory.documentTranslator(
                        LlmChoice.of(SKILL.toSettings().withEffort(LlmEffort.HIGH)), "my-skill", DocumentFormat.DOCX))
                .isPresent();
        assertThat(factory.documentTranslator(
                        LlmChoice.of(new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_OPUS_5_5)),
                        null,
                        DocumentFormat.MARKDOWN))
                .isEmpty();
        assertThat(factory.documentTranslator(null, null, DocumentFormat.MARKDOWN))
                .isEmpty();
    }

    @Test
    void shouldRejectFormatsWithoutASkill() {
        var factory = new TranslatorFactory(dir);

        assertThatThrownBy(() -> factory.documentTranslator(SKILL, null, DocumentFormat.XLSX))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("supports only");
    }

    @Test
    void shouldReadTheSettingsOfTheForm() throws ToolException {
        var factory = new TranslatorFactory(dir);

        var settings =
                factory.settingsOf(Map.of("provider", "claude-chat", "model", "claude-haiku-5.5", "effort", "low"));

        assertThat(settings)
                .isEqualTo(LlmChoice.of(
                        new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_HAIKU_5_5, LlmEffort.LOW, null)));
        assertThat(factory.settingsOf(Map.of("provider", "dummy"))).isNull();
        assertThatThrownBy(() -> factory.settingsOf(Map.of("provider", "deepseek", "model", "claude-haiku-5.5")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("does not run claude-haiku-5.5");
    }
}
