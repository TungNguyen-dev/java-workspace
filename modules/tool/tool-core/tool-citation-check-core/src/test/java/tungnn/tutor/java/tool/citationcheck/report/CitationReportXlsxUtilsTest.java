package tungnn.tutor.java.tool.citationcheck.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.citationcheck.model.CitationOccurrence;
import tungnn.tutor.java.tool.citationcheck.model.CitationReport;
import tungnn.tutor.java.tool.citationcheck.model.InternalIssue;
import tungnn.tutor.java.tool.citationcheck.model.ReferenceEntry;
import tungnn.tutor.java.tool.citationcheck.model.Verification;
import tungnn.tutor.java.tool.citationcheck.model.VerifyStatus;

class CitationReportXlsxUtilsTest {

    @Test
    void writesColouredVerifySheetAndSummary() throws IOException {
        var good = new ReferenceEntry("1", "raw", "Nguyen A", 2020, "Good", "J", "10.1000/a", null);
        var bad = new ReferenceEntry("2", "raw", "Lee K", 2019, "Bad", "J", null, "https://x.org");
        var report = new CitationReport(
                "doc.docx",
                List.of(good, bad),
                List.of(new CitationOccurrence(List.of("1", "2", "9"), 3, "Body", "context")),
                List.of(new InternalIssue("UNKNOWN_CITATION", "9", "missing")),
                List.of(
                        new Verification("1", VerifyStatus.OK, "HTTP 200", true, ""),
                        new Verification("2", VerifyStatus.NG, "HTTP 404", false, "The page does not exist")),
                true);

        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(CitationReportXlsxUtils.write(report)))) {
            var verify = workbook.getSheet(CitationReportXlsxUtils.VERIFY_SHEET);
            assertThat(verify.getRow(0).getCell(11).getStringCellValue()).isEqualTo("Result");
            assertThat(verify.getRow(1).getCell(11).getStringCellValue()).isEqualTo("OK");
            assertThat(verify.getRow(1).getCell(11).getCellStyle().getFillForegroundColor())
                    .isEqualTo(IndexedColors.LIGHT_GREEN.getIndex());
            assertThat(verify.getRow(2).getCell(11).getCellStyle().getFillForegroundColor())
                    .isEqualTo(IndexedColors.ROSE.getIndex());
            assertThat(verify.getRow(2).getCell(12).getStringCellValue()).isEqualTo("The page does not exist");
            assertThat(verify.getRow(3).getCell(11).getStringCellValue()).isEqualTo("NG");
            assertThat(verify.getRow(3).getCell(12).getStringCellValue()).contains("missing from the reference list");
            assertThat(verify.getRow(1).getCell(8).getHyperlink().getAddress()).isEqualTo("https://doi.org/10.1000/a");

            assertThat(workbook.getSheet(CitationReportXlsxUtils.INTERNAL_SHEET)
                            .getRow(1)
                            .getCell(1)
                            .getStringCellValue())
                    .isEqualTo("UNKNOWN_CITATION");
            var summary = workbook.getSheet(CitationReportXlsxUtils.SUMMARY_SHEET);
            assertThat(summary.getRow(4).getCell(0).getStringCellValue()).isEqualTo("References");
            assertThat(summary.getRow(4).getCell(1).getStringCellValue()).isEqualTo("2");
        }
    }
}
