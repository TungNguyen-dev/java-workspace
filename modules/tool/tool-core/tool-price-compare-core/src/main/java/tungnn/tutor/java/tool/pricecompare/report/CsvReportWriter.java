package tungnn.tutor.java.tool.pricecompare.report;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import tungnn.tutor.java.csv.CsvFormatUtils;
import tungnn.tutor.java.csv.CsvUtils;
import tungnn.tutor.java.tool.pricecompare.service.PriceCompareResult;

public final class CsvReportWriter {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private CsvReportWriter() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static void write(Path file, List<PriceCompareResult> results) {
        var rows = ReportRow.rowsOf(results);
        CsvUtils.writeStream(
                file, rows.stream(), ReportRow.HEADERS, ReportRow::toCsvRecord, CsvFormatUtils.defaultFormat());
        addBom(file);
    }

    // Without a BOM, Excel reads the file as ANSI and garbles Vietnamese titles and the dong sign.
    private static void addBom(Path file) {
        try {
            var content = Files.readAllBytes(file);
            var withBom = new byte[UTF8_BOM.length + content.length];
            System.arraycopy(UTF8_BOM, 0, withBom, 0, UTF8_BOM.length);
            System.arraycopy(content, 0, withBom, UTF8_BOM.length, content.length);
            Files.write(file, withBom);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file, e);
        }
    }
}
