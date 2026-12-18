package tungnn.tutor.java.tool.hub.plugin.doctrans;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentFormat;
import tungnn.tutor.java.tool.hub.api.ToolException;

class TranslatorFactoryTest {

    @TempDir
    Path dir;

    @Test
    void shouldKeepTheSkillOutOfTheTextProviders() {
        var factory = new TranslatorFactory(dir);

        assertThatCode(factory::defaultModel).doesNotThrowAnyException();
        assertThatThrownBy(() -> factory.create("claude-skill:opus"))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("whole documents only");
    }

    @Test
    void shouldCreateADocumentTranslatorOnlyForTheSkillSpec() throws ToolException {
        var factory = new TranslatorFactory(dir);

        assertThat(factory.documentTranslator("claude-skill:opus", DocumentFormat.MARKDOWN))
                .isPresent();
        assertThat(factory.documentTranslator("claude-skill:opus-5.5@high", DocumentFormat.DOCX))
                .isPresent();
        assertThat(factory.documentTranslator("claude-chat:opus", DocumentFormat.MARKDOWN))
                .isEmpty();
    }

    @Test
    void shouldRejectABadSkillEffort() {
        var factory = new TranslatorFactory(dir);

        assertThatThrownBy(() -> factory.documentTranslator("claude-skill:opus:turbo", DocumentFormat.MARKDOWN))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Invalid Claude skill model");
    }

    @Test
    void shouldRejectASkillWithoutAModel() {
        var factory = new TranslatorFactory(dir);

        assertThatThrownBy(() -> factory.documentTranslator("claude-skill", DocumentFormat.MARKDOWN))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("needs a model");
    }

    @Test
    void shouldRejectFormatsWithoutASkill() {
        var factory = new TranslatorFactory(dir);

        assertThatThrownBy(() -> factory.documentTranslator("claude-skill:opus", DocumentFormat.XLSX))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("supports only");
    }
}
