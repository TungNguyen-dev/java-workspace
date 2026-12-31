package tungnn.tutor.java.spring.fileimport.infrastructure;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.spring.fileimport.application.ImportFileException;
import tungnn.tutor.java.spring.fileimport.application.ImportParser;
import tungnn.tutor.java.spring.fileimport.application.ImportRow;
import tungnn.tutor.java.spring.fileimport.domain.ImportFormat;

@Component
public class JsonImportParser implements ImportParser {

    private static final int MAX_PLAIN_SCALE = 100;

    private final JsonMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    @Override
    public ImportFormat format() {
        return ImportFormat.JSON;
    }

    @Override
    public List<ImportRow> parse(Path file, int maxRows) {
        try (JsonParser parser = mapper.createParser(file)) {
            if (parser.nextToken() != JsonToken.START_ARRAY) {
                throw invalid("JSON root must be an array of objects");
            }
            List<ImportRow> rows = new ArrayList<>();
            Set<String> columns = new HashSet<>();
            for (JsonToken token = parser.nextToken(); token != JsonToken.END_ARRAY; token = parser.nextToken()) {
                if (token != JsonToken.START_OBJECT) {
                    throw invalid("JSON element " + (rows.size() + 1) + " is not an object");
                }
                if (rows.size() == maxRows) {
                    throw ImportParser.tooManyRows(maxRows);
                }
                ImportRow row = toRow(rows.size() + 1, parser.readValueAsTree());
                columns.addAll(row.values().keySet());
                rows.add(row);
            }
            if (parser.nextToken() != null) {
                throw invalid("Unexpected content after the JSON array");
            }
            if (!rows.isEmpty()) {
                ImportParser.requireColumns(columns);
            }
            return rows;
        } catch (ImportFileException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ImportFileException("File is not readable JSON", e);
        }
    }

    private static ImportRow toRow(int rowNumber, JsonNode element) {
        Map<String, String> values = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> property : element.properties()) {
            String column = property.getKey().toLowerCase(Locale.ROOT);
            JsonNode value = property.getValue();
            if (value.isContainer() && COLUMNS.contains(column)) {
                throw invalid("JSON element " + rowNumber + ": " + column + " must be a single value");
            }
            values.put(column, text(value));
        }
        return new ImportRow(rowNumber, values);
    }

    private static String text(JsonNode value) {
        if (value.isNull()) {
            return "";
        }
        if (value.isNumber()) {
            BigDecimal number = value.decimalValue();
            // A huge exponent would expand into gigabytes of digits
            return Math.abs(number.scale()) > MAX_PLAIN_SCALE ? number.toString() : number.toPlainString();
        }
        return value.isString() ? value.stringValue() : value.toString();
    }

    private static ImportFileException invalid(String message) {
        return new ImportFileException(HttpStatus.BAD_REQUEST, message);
    }
}
