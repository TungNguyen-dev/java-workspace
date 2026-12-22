package tungnn.tutor.java.tool.hub.plugin.docconv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;

class ConverterSupportTest {

    @Test
    void shouldStripTheDirectoryAndTheExtensionFromAFileName() {
        assertThat(ConverterSupport.baseName("a/b\\report.v2.docx")).isEqualTo("report.v2");
        assertThat(ConverterSupport.baseName(".env")).isEqualTo(".env");
        assertThat(ConverterSupport.baseName(" ")).isEqualTo("output");
    }

    @Test
    void shouldAcceptOnlyTheExpectedExtensionsIgnoringCase() {
        var file = new ToolFile("Notes.MD", null, null);

        assertThatCode(() -> ConverterSupport.requireExtension(file, ".md")).doesNotThrowAnyException();
        assertThatThrownBy(() -> ConverterSupport.requireExtension(file, ".docx"))
                .isInstanceOf(ToolException.class)
                .hasMessage("File 'Notes.MD' has the wrong format, expected: .docx");
        assertThatThrownBy(() -> ConverterSupport.requireExtension(null, ".docx"))
                .isInstanceOf(ToolException.class)
                .hasMessage("Invalid file name");
    }

    @Test
    void shouldReturnAFileOnlyWhenADownloadIsAsked() {
        assertThat(ConverterSupport.textResult("text", "preview", "a.txt", "text/plain")
                        .data())
                .isEqualTo("text");

        var file = (ToolFile) ConverterSupport.textResult("text", "download", "a.txt", "text/plain")
                .data();

        assertThat(file.filename()).isEqualTo("a.txt");
        assertThat(file.contentType()).isEqualTo("text/plain; charset=UTF-8");
        assertThat(file.content()).isEqualTo("text".getBytes(StandardCharsets.UTF_8));
    }
}
