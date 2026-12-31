package tungnn.tutor.java.spring.fileimport.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;
import tungnn.tutor.java.csv.CsvFormatUtils;
import tungnn.tutor.java.csv.CsvUtils;
import tungnn.tutor.java.spring.fileimport.application.ImportFileException;
import tungnn.tutor.java.spring.fileimport.application.ImportParser;
import tungnn.tutor.java.spring.fileimport.application.ImportRow;
import tungnn.tutor.java.spring.fileimport.domain.ImportFormat;

@Component
public class CsvImportParser implements ImportParser {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    @Override
    public ImportFormat format() {
        return ImportFormat.CSV;
    }

    @Override
    public List<ImportRow> parse(Path file, int maxRows) {
        Path source = null;
        try {
            source = withoutBom(file);
            List<CSVRecord> records = readRecords(source, maxRows);
            if (records.isEmpty()) {
                return List.of();
            }
            if (records.size() > maxRows) {
                throw ImportParser.tooManyRows(maxRows);
            }
            List<String> headers = records.getFirst().getParser().getHeaderNames();
            ImportParser.requireColumns(headers.stream()
                    .map(header -> header.toLowerCase(Locale.ROOT))
                    .toList());
            return records.stream().map(record -> toRow(record, headers)).toList();
        } catch (ImportFileException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new ImportFileException("File is not a readable UTF-8 CSV", e);
        } finally {
            if (source != null && !source.equals(file)) {
                delete(source);
            }
        }
    }

    private static List<CSVRecord> readRecords(Path source, int maxRows) {
        try (var records =
                CsvUtils.readAsStream(source, Function.<CSVRecord>identity(), CsvFormatUtils.defaultFormat())) {
            return records.limit(maxRows + 1L).toList();
        }
    }

    private static ImportRow toRow(CSVRecord record, List<String> headers) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < Math.min(headers.size(), record.size()); i++) {
            values.put(headers.get(i).toLowerCase(Locale.ROOT), record.get(i));
        }
        return new ImportRow(Math.toIntExact(record.getRecordNumber() + 1), values);
    }

    // A BOM left in place would become part of the first header, or break it when that header is quoted
    private static Path withoutBom(Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            if (!Arrays.equals(input.readNBytes(UTF8_BOM.length), UTF8_BOM)) {
                return file;
            }
            Path stripped = Files.createTempFile("file-import-", ".csv");
            Files.copy(input, stripped, StandardCopyOption.REPLACE_EXISTING);
            return stripped;
        }
    }

    private static void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
