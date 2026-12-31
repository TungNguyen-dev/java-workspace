package tungnn.tutor.java.spring.fileimport.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.spring.fileimport.application.ImportFileException;
import tungnn.tutor.java.spring.fileimport.application.ImportParser;

class ImportParserTest {

    private final ImportParser csv = new CsvImportParser();
    private final ImportParser xlsx = new XlsxImportParser();
    private final ImportParser json = new JsonImportParser();

    @TempDir
    Path directory;

    @Test
    void csvStripsBomBeforeAQuotedHeader() throws IOException {
        Path file = write("\uFEFF\"SKU\",Name,Price,Quantity\nA-1,\"Tea, green\",1.50,3\n\nA-2,Cup,2,1\n");

        assertThat(csv.parse(file, 10))
                .satisfiesExactly(
                        row -> {
                            assertThat(row.rowNumber()).isEqualTo(2);
                            assertThat(row.values()).containsEntry("sku", "A-1").containsEntry("name", "Tea, green");
                        },
                        row -> assertThat(row.values()).containsEntry("sku", "A-2"));
    }

    @Test
    void csvRejectsMissingColumnsTooManyRowsAndBrokenContent() throws IOException {
        assertThatThrownBy(() -> csv.parse(write("sku,name\nA,B\n"), 10))
                .hasMessage("Missing columns: price, quantity");
        assertThatThrownBy(() -> csv.parse(write("sku,name,price,quantity\nA,B,1,1\nC,D,1,1\n"), 1))
                .hasMessage("File has more than 1 data rows");
        assertThatThrownBy(() -> csv.parse(write("sku,name,price,quantity\n\"A,B,1,1\n"), 10))
                .isInstanceOf(ImportFileException.class);
    }

    @Test
    void xlsxKeepsExactNumbersAndSkipsBlankRows() throws IOException {
        Path file = directory.resolve("products.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                OutputStream output = Files.newOutputStream(file)) {
            Sheet sheet = workbook.createSheet();
            Row header = sheet.createRow(0);
            for (int i = 0; i < ImportParser.COLUMNS.size(); i++) {
                header.createCell(i).setCellValue(ImportParser.COLUMNS.get(i));
            }
            CellStyle twoDecimals = workbook.createCellStyle();
            twoDecimals.setDataFormat(workbook.createDataFormat().getFormat("0.00"));
            Row row = sheet.createRow(2);
            row.createCell(0).setCellValue("A-1");
            row.createCell(1).setCellValue("Tea");
            row.createCell(2).setCellValue(9.999);
            row.getCell(2).setCellStyle(twoDecimals);
            row.createCell(3).setCellFormula("1+2");
            workbook.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(row.getCell(3));
            workbook.write(output);
        }

        assertThat(xlsx.parse(file, 10)).singleElement().satisfies(row -> {
            assertThat(row.rowNumber()).isEqualTo(3);
            assertThat(row.values())
                    .containsEntry("sku", "A-1")
                    .containsEntry("price", "9.999")
                    .containsEntry("quantity", "3");
        });
        assertThatThrownBy(() -> xlsx.parse(file, 1)).hasMessage("File has more than 1 data rows");
        assertThatThrownBy(() -> xlsx.parse(write("not a zip"), 10)).hasMessage("File is not a readable XLSX workbook");
    }

    @Test
    void jsonReadsAnArrayOfObjects() throws IOException {
        Path file = write("[{\"SKU\":\"A-1\",\"name\":\"Tea\",\"price\":1234567890.12,\"quantity\":null}]");

        assertThat(json.parse(file, 10))
                .singleElement()
                .satisfies(row -> assertThat(row.values())
                        .containsEntry("sku", "A-1")
                        .containsEntry("price", "1234567890.12")
                        .containsEntry("quantity", ""));
    }

    @Test
    void jsonRejectsOtherShapes() throws IOException {
        assertThatThrownBy(() -> json.parse(write("{\"sku\":\"A\"}"), 10))
                .hasMessage("JSON root must be an array of objects");
        assertThatThrownBy(() -> json.parse(write("[1]"), 10)).hasMessage("JSON element 1 is not an object");
        assertThatThrownBy(() -> json.parse(write("[{\"sku\":\"A\"}]"), 10)).hasMessageStartingWith("Missing columns");
        assertThatThrownBy(() -> json.parse(write("[{\"sku\":"), 10)).hasMessage("File is not readable JSON");
        assertThatThrownBy(() -> json.parse(write("[] []"), 10)).isInstanceOf(ImportFileException.class);
    }

    private Path write(String content) throws IOException {
        return Files.writeString(Files.createTempFile(directory, "input", ".tmp"), content);
    }
}
