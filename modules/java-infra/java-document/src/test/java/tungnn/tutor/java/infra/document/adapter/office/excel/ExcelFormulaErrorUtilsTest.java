package tungnn.tutor.java.infra.document.adapter.office.excel;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ExcelFormulaErrorUtilsTest {

    private static boolean reportsError(String formula) throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var cell = workbook.createSheet("S").createRow(0).createCell(0);
            cell.setCellFormula(formula);
            return ExcelFormulaErrorUtils.inspect("S", cell).isPresent();
        }
    }

    @Test
    void shouldIgnoreErrorTokensInsideStringLiterals() throws Exception {
        assertThat(reportsError("IFERROR(A1/B1,\"#DIV/0!\")")).isFalse();
        assertThat(reportsError("IF(A1=\"#N/A\",0,1)")).isFalse();
    }

    @Test
    void shouldIgnoreErrorTokensInsideQuotedSheetNames() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            workbook.createSheet("#REF! data");
            var cell = workbook.createSheet("S").createRow(0).createCell(0);
            cell.setCellFormula("'#REF! data'!A1");

            assertThat(ExcelFormulaErrorUtils.inspect("S", cell)).isEmpty();
        }
    }

    @Test
    void shouldStillReportRealErrorTokens() throws Exception {
        assertThat(reportsError("SUM(#REF!)")).isTrue();
    }
}
