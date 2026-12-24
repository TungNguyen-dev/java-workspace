package tungnn.tutor.java.tool.hub.plugin.citationcheck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.citationcheck.CitationCheckService;
import tungnn.tutor.java.tool.citationcheck.verify.HttpFetcher;
import tungnn.tutor.java.tool.citationcheck.verify.SourceVerifier;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;

class CitationCheckToolTest {

    private static final String DOCUMENT = """
        # Body

        A claim [1].

        # References

        1. Nguyen A. Milk duct obstruction in lactation. J Obstet. 2020;5:1-3. doi:10.1000/abc.
        """;

    private static CitationCheckTool tool() {
        var verifier = new SourceVerifier(url -> new HttpFetcher.HttpResult(
                200,
                "{\"message\":{\"title\":[\"Milk duct obstruction in"
                        + " lactation\"],\"issued\":{\"date-parts\":[[2020]]},\"author\":[{\"family\":\"Nguyen\"}]}}",
                url));
        return new CitationCheckTool(new CitationCheckService(verifier, 0));
    }

    @Test
    void returnsAWorkbookAndASummary() throws ToolException, IOException {
        var file = new ToolFile("paper.md", "text/markdown", DOCUMENT.getBytes(StandardCharsets.UTF_8));

        var result = tool().execute(null, Map.of("file", file, "online", true));

        var report = (ToolFile) result.data();
        assertThat(report.filename()).isEqualTo("paper.citations.xlsx");
        assertThat(result.message()).contains("1 references", "OK 1 / NG 0");
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(report.content()))) {
            assertThat(workbook.getSheet("Verify").getRow(1).getCell(11).getStringCellValue())
                    .isEqualTo("OK");
        }
    }

    @Test
    void rejectsMissingAndUnsupportedFiles() {
        assertThatThrownBy(() -> tool().execute(null, Map.of())).isInstanceOf(ToolException.class);
        assertThatThrownBy(() -> tool().execute(null, Map.of("file", new ToolFile("a.pdf", null, new byte[0]))))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Unsupported");
    }
}
