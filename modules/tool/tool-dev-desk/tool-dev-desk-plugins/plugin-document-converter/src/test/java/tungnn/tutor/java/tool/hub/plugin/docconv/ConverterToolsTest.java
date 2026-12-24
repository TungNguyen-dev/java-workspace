package tungnn.tutor.java.tool.hub.plugin.docconv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;

class ConverterToolsTest {

    private static ToolFile docx(Map<String, Object> input) throws ToolException {
        return (ToolFile) new MarkdownToDocxTool().execute(null, input).data();
    }

    @Test
    void shouldKeepTheTextThroughMarkdownToDocxAndBack() throws Exception {
        var file = docx(Map.of("markdown", "# Title\n\nSome **bold** text", "filename", "notes.md"));

        var markdown = (String)
                new DocxToMarkdownTool().execute(null, Map.of("file", file)).data();

        assertThat(file.filename()).isEqualTo("notes.docx");
        assertThat(markdown).contains("# Title", "**bold**");
    }

    @Test
    void shouldExtractThePlainTextOfADocument() throws Exception {
        var file = docx(Map.of("markdown", "Hello from Word"));

        var result = new ExtractTextTool().execute(null, Map.of("file", file));

        assertThat((String) result.data()).contains("Hello from Word");
    }

    @Test
    void shouldPreferTheUploadedFileOverThePastedText() throws Exception {
        var upload = new ToolFile("upload.md", "text/markdown", "from file".getBytes(StandardCharsets.UTF_8));

        assertThat(docx(Map.of("file", upload, "markdown", "pasted")).filename())
                .isEqualTo("upload.docx");
    }

    @Test
    void shouldRejectAMissingSourceAndABadFontSize() {
        assertThatThrownBy(() -> docx(Map.of())).hasMessage("Upload an .md file or paste Markdown content");
        assertThatThrownBy(() -> docx(Map.of("markdown", "a", "bodySize", new BigDecimal("5"))))
                .hasMessage("Font size must be between 6 and 72 pt");
        assertThatThrownBy(() -> docx(Map.of("markdown", "a", "bodySize", new BigDecimal("10.5"))))
                .hasMessage("Font size must be a whole number between 6 and 72 pt");
    }
}
