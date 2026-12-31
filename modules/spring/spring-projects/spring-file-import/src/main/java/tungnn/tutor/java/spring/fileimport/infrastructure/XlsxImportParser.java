package tungnn.tutor.java.spring.fileimport.infrastructure;

import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import tungnn.tutor.java.spring.fileimport.application.ImportFileException;
import tungnn.tutor.java.spring.fileimport.application.ImportParser;
import tungnn.tutor.java.spring.fileimport.application.ImportRow;
import tungnn.tutor.java.spring.fileimport.domain.ImportFormat;

@Component
public class XlsxImportParser implements ImportParser {

    private static final int MAX_ENTRY_BYTES = 50 * 1024 * 1024;
    private static final Set<String> NUMERIC_COLUMNS = Set.of("price", "quantity");

    static {
        // These POI limits are JVM-wide
        ZipSecureFile.setMinInflateRatio(0.01);
        ZipSecureFile.setMaxEntrySize(MAX_ENTRY_BYTES);
        IOUtils.setByteArrayMaxOverride(MAX_ENTRY_BYTES);
    }

    @Override
    public ImportFormat format() {
        return ImportFormat.XLSX;
    }

    @Override
    public List<ImportRow> parse(Path file, int maxRows) {
        try (OPCPackage opcPackage = OPCPackage.open(file.toFile(), PackageAccess.READ);
                XSSFWorkbook workbook = new XSSFWorkbook(opcPackage)) {
            return readSheet(workbook.getSheetAt(0), maxRows);
        } catch (ImportFileException e) {
            throw e;
        } catch (Exception e) {
            throw new ImportFileException("File is not a readable XLSX workbook", e);
        }
    }

    private static List<ImportRow> readSheet(Sheet sheet, int maxRows) {
        if (sheet.getLastRowNum() > maxRows) {
            throw ImportParser.tooManyRows(maxRows);
        }
        DataFormatter formatter = new DataFormatter(Locale.US);
        formatter.setUseCachedValuesForFormulaCells(true);

        Map<Integer, String> headers = new LinkedHashMap<>();
        Row headerRow = sheet.getRow(0);
        if (headerRow != null) {
            for (Cell cell : headerRow) {
                String header = formatter.formatCellValue(cell).strip().toLowerCase(Locale.ROOT);
                if (!header.isEmpty()) {
                    headers.put(cell.getColumnIndex(), header);
                }
            }
        }
        ImportParser.requireColumns(headers.values());

        List<ImportRow> rows = new ArrayList<>();
        for (Row row : sheet) {
            if (row.getRowNum() == 0) {
                continue;
            }
            Map<String, String> values = new LinkedHashMap<>();
            headers.forEach((column, header) -> values.put(header, read(row.getCell(column), header, formatter)));
            if (values.values().stream().anyMatch(value -> !value.isBlank())) {
                rows.add(new ImportRow(row.getRowNum() + 1, values));
            }
        }
        return rows;
    }

    private static String read(Cell cell, String header, DataFormatter formatter) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        // The displayed text of a number may be rounded by its cell format, which would silently change the value
        if (NUMERIC_COLUMNS.contains(header) && type == CellType.NUMERIC && !DateUtil.isCellDateFormatted(cell)) {
            // 15 significant digits is the precision Excel itself keeps
            return BigDecimal.valueOf(cell.getNumericCellValue())
                    .round(new MathContext(15))
                    .stripTrailingZeros()
                    .toString();
        }
        return formatter.formatCellValue(cell).strip();
    }
}
