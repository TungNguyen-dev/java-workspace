package tungnn.tutor.java.tool.hub.plugin.docstrans;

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

        assertThat(TranslatorFactory.PROVIDERS).doesNotContain(TranslatorFactory.CLAUDE_CLI_SKILL);
        assertThat(TranslatorFactory.DOCUMENT_PROVIDERS).contains(TranslatorFactory.CLAUDE_CLI_SKILL);
        assertThatCode(factory::defaultProvider).doesNotThrowAnyException();
    }

    @Test
    void shouldCreateADocumentTranslatorOnlyForTheSkillProvider() throws ToolException {
        var factory = new TranslatorFactory(dir);

        assertThat(factory.documentTranslator("claude-cli-skill", null, DocumentFormat.MARKDOWN))
                .isPresent();
        assertThat(factory.documentTranslator("claude-cli-skill", "opus", DocumentFormat.DOCX))
                .isPresent();
        assertThat(factory.documentTranslator("claude-cli", null, DocumentFormat.MARKDOWN))
                .isEmpty();
    }

    @Test
    void shouldRejectFormatsWithoutASkill() {
        var factory = new TranslatorFactory(dir);

        assertThatThrownBy(() -> factory.documentTranslator("claude-cli-skill", null, DocumentFormat.XLSX))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("supports only");
    }
}
