package tungnn.tutor.java.spring.fileimport.application;

import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import org.springframework.http.HttpStatus;
import tungnn.tutor.java.spring.fileimport.domain.ImportFormat;

public interface ImportParser {

    List<String> COLUMNS = List.of("sku", "name", "price", "quantity");

    ImportFormat format();

    List<ImportRow> parse(Path file, int maxRows);

    static void requireColumns(Collection<String> columns) {
        List<String> missing =
                COLUMNS.stream().filter(column -> !columns.contains(column)).toList();
        if (!missing.isEmpty()) {
            throw new ImportFileException(HttpStatus.BAD_REQUEST, "Missing columns: " + String.join(", ", missing));
        }
    }

    static ImportFileException tooManyRows(int maxRows) {
        return new ImportFileException(HttpStatus.BAD_REQUEST, "File has more than " + maxRows + " data rows");
    }
}
