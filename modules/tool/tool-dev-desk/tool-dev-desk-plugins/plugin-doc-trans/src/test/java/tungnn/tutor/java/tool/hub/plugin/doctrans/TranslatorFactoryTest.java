package tungnn.tutor.java.tool.hub.plugin.doctrans;

import static org.assertj.core.api.Assertions.assertThat;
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

    private static final LlmChoice CLAUDE =
            LlmChoice.of(new LlmSettings(LlmProvider.CLAUDE_CLI, LlmModel.CLAUDE_OPUS_5_6));

    @TempDir
    Path dir;

    @Test
    void shouldCreateADocumentTranslatorOnlyForASkillName() throws ToolException {
        var factory = new TranslatorFactory(dir);

        assertThat(factory.documentTranslator(CLAUDE, "my-skill", DocumentFormat.MARKDOWN))
                .isPresent();
        assertThat(factory.documentTranslator(
                        LlmChoice.of(CLAUDE.toSettings().withEffort(LlmEffort.HIGH)), "my-skill", DocumentFormat.DOCX))
                .isPresent();
        assertThat(factory.documentTranslator(CLAUDE, " ", DocumentFormat.MARKDOWN))
                .isEmpty();
        assertThat(factory.documentTranslator(null, null, DocumentFormat.MARKDOWN))
                .isEmpty();
    }

    @Test
    void shouldRejectASkillWithoutTheClaudeCli() {
        var factory = new TranslatorFactory(dir);

        assertThatThrownBy(() -> factory.documentTranslator(null, "my-skill", DocumentFormat.MARKDOWN))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("needs the claude-cli provider");
    }

    @Test
    void shouldRejectFormatsWithoutASkill() {
        var factory = new TranslatorFactory(dir);

        assertThatThrownBy(() -> factory.documentTranslator(CLAUDE, "my-skill", DocumentFormat.XLSX))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("supports only");
    }

    @Test
    void shouldReadTheSettingsOfTheForm() throws ToolException {
        var factory = new TranslatorFactory(dir);

        var settings =
                factory.settingsOf(Map.of("provider", "claude-cli", "model", "claude-haiku-5.5", "effort", "low"));

        assertThat(settings)
                .isEqualTo(LlmChoice.of(
                        new LlmSettings(LlmProvider.CLAUDE_CLI, LlmModel.CLAUDE_HAIKU_5_5, LlmEffort.LOW, null)));
        assertThat(factory.settingsOf(Map.of("provider", "dummy"))).isNull();
        assertThatThrownBy(() -> factory.settingsOf(Map.of("provider", "deepseek", "model", "claude-haiku-5.5")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("does not run claude-haiku-5.5");
    }
}
