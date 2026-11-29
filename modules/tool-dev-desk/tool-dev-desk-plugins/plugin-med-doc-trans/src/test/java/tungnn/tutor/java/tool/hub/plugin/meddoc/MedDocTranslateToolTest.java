package tungnn.tutor.java.tool.hub.plugin.meddoc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;

class MedDocTranslateToolTest {

    private final MedDocTranslateTool tool = new MedDocTranslateTool();

    @Test
    void shouldExposeFileLanguageAndProviderParams() {
        assertThat(tool.params())
                .extracting(p -> p.name())
                .contains(
                        "file",
                        "targetLang",
                        "provider",
                        "step-translate",
                        "step-export",
                        "llm-translate",
                        "llm-format-target",
                        "zipOutputs")
                .doesNotContain(
                        "model", "steps", "llm", "refineVietnamese", "step-load", "step-glossary", "llm-export");
    }

    @Test
    void shouldRejectWhenNoStepIsSelected() {
        var md = new ToolFile("book.md", "text/markdown", "# a".getBytes());
        var in = new HashMap<String, Object>(Map.of("file", md, "targetLang", "VI"));
        tool.params().stream().filter(p -> p.name().startsWith("step-")).forEach(p -> in.put(p.name(), false));

        assertThatThrownBy(() -> tool.execute(null, in))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Select at least one step");
    }

    @Test
    void shouldRejectInvalidStepLlm() {
        var md = new ToolFile("book.md", "text/markdown", "# a".getBytes());

        assertThatThrownBy(() -> tool.execute(null, Map.of("file", md, "targetLang", "VI", "llm-translate", "nope:x")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("translate");
    }

    @Test
    void shouldRejectMissingFile() {
        assertThatThrownBy(() -> tool.execute(null, Map.of())).isInstanceOf(ToolException.class);
    }

    @Test
    void shouldRejectUnsupportedExtension() {
        var pdf = new ToolFile("book.pdf", "application/pdf", new byte[] {1});

        assertThatThrownBy(() -> tool.execute(null, Map.of("file", pdf, "targetLang", "VI")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Unsupported file");
    }
}
