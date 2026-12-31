package tungnn.tutor.java.tool.citationcheck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class CitationCheckAppTest {

    @Test
    void shouldParseFileAndOptions() {
        assertThat(CitationCheckApp.parse(new String[] {"paper.docx"}))
                .isEqualTo(new CitationCheckApp.Options(Path.of("paper.docx"), null, true));
        assertThat(CitationCheckApp.parse(new String[] {"--offline", "--out=report.xlsx", "a.docx", "b.docx"}))
                .isEqualTo(new CitationCheckApp.Options(Path.of("b.docx"), Path.of("report.xlsx"), false));
    }

    @Test
    void shouldRejectBadArguments() {
        assertThatThrownBy(() -> CitationCheckApp.parse(new String[] {"--offline"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Missing input file");
        assertThatThrownBy(() -> CitationCheckApp.parse(new String[] {"--nope", "a.docx"}))
                .hasMessage("Unknown option: --nope");
        assertThatThrownBy(() -> CitationCheckApp.parse(new String[] {"a.docx", "--out"}))
                .hasMessage("Missing value for --out");
        assertThatThrownBy(() -> CitationCheckApp.parse(new String[] {"a.docx", "--out", "--offline"}))
                .hasMessage("Missing value for --out");
    }
}
