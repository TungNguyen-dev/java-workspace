package tungnn.tutor.java.infra.document.adapter.office.excel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ExcelEditorUtilsTest {

    private static Sheet sheetWithRows(XSSFWorkbook workbook, String... values) {
        var sheet = workbook.createSheet("S");
        for (var i = 0; i < values.length; i++) {
            if (values[i] != null) {
                sheet.createRow(i).createCell(0).setCellValue(values[i]);
            }
        }
        return sheet;
    }

    private static List<String> column(Sheet sheet) {
        return java.util.stream.IntStream.rangeClosed(0, sheet.getLastRowNum())
                .mapToObj(i -> sheet.getRow(i) == null || sheet.getRow(i).getCell(0) == null
                        ? "-"
                        : sheet.getRow(i).getCell(0).getStringCellValue())
                .toList();
    }

    @Test
    void shouldInsertCopyOfTemplateRowAfterIt() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0", "r1", "r2", "r3");

            ExcelEditorUtils.insertRow(sheet, 1);

            assertThat(column(sheet)).containsExactly("r0", "r1", "", "r2", "r3");
        }
    }

    @Test
    void shouldLeaveSheetUntouchedWhenInsertTemplateRowIsMissing() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0", null, "r2", "r3");

            assertThatThrownBy(() -> ExcelEditorUtils.insertRow(sheet, 1))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThat(column(sheet)).containsExactly("r0", "-", "r2", "r3");
        }
    }

    @Test
    void shouldCloneRowsBelowTheSourceAndPushLaterRowsDown() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0", "r1", "r2", "r3", "r4", "r5");

            ExcelEditorUtils.cloneRows(sheet, 1, 2, sheet, 4);

            assertThat(column(sheet)).containsExactly("r0", "r1", "r2", "r3", "r1", "r2", "r4", "r5");
        }
    }

    @Test
    void shouldCloneRowsAboveTheSourceInsteadOfOverwriting() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0", "r1", "r2", "r3", "r4", "r5");

            ExcelEditorUtils.cloneRows(sheet, 3, 4, sheet, 1);

            assertThat(column(sheet)).containsExactly("r0", "r3", "r4", "r1", "r2", "r3", "r4", "r5");
        }
    }

    @Test
    void shouldCloneRowsWhenDestinationOverlapsTheSourceRange() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0", "r1", "r2", "r3", "r4", "r5");

            ExcelEditorUtils.cloneRows(sheet, 2, 4, sheet, 3);

            assertThat(column(sheet)).containsExactly("r0", "r1", "r2", "r2", "r3", "r4", "r3", "r4", "r5");
        }
    }

    @Test
    void shouldMoveMergedRegionsWhenRowsAreShifted() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0", "r1", "r2", "r3", "r4");
            sheet.addMergedRegion(new CellRangeAddress(2, 3, 0, 1));

            ExcelEditorUtils.cloneRows(sheet, 0, 0, sheet, 0);

            assertThat(sheet.getMergedRegions()).containsExactly(new CellRangeAddress(3, 4, 0, 1));
        }
    }

    @Test
    void shouldCopyRowsOntoAnOverlappingRangeWithoutReadingOverwrittenRows() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0", "r1", "r2", "r3", "r4", "r5");

            ExcelEditorUtils.copyRows(sheet, 1, 2, 2);

            assertThat(column(sheet)).containsExactly("r0", "r1", "r1", "r2", "r4", "r5");
        }
    }

    @Test
    void shouldLeaveRowsUntouchedWhenCopyingOntoThemselves() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0", "r1", "r2", "r3");

            ExcelEditorUtils.copyRows(sheet, 1, 2, 1);

            assertThat(column(sheet)).containsExactly("r0", "r1", "r2", "r3");
        }
    }

    @Test
    void shouldCopyCommentWhenCloningRow() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = sheetWithRows(workbook, "r0");
            ExcelDrawingUtils.addCellComment(sheet.getRow(0).getCell(0), "me", "note");

            var clone = ExcelEditorUtils.cloneRow(sheet, 1, 0);

            assertThat(clone.getCell(0).getCellComment().getString().getString()).isEqualTo("note");
        }
    }

    @Test
    void shouldReadAndWriteCellsByAddress() throws Exception {
        try (var workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("S");

            ExcelEditorUtils.setCellValue(sheet, "B3", 42);
            ExcelEditorUtils.setCellValue(sheet, "C3", "text");

            assertThat(ExcelEditorUtils.getCellValue(sheet, "B3")).isEqualTo(42.0);
            assertThat(ExcelEditorUtils.getCellValue(sheet, "C3")).isEqualTo("text");
            assertThat(ExcelEditorUtils.getCellValue(sheet, "Z9")).isNull();
            assertThat(ExcelEditorUtils.getOrCreateCell(sheet, "B3").getColumnIndex())
                    .isEqualTo(1);
        }
    }
}
