package tungnn.tutor.java.foundation.jdbc.extractor;

import java.sql.Connection;
import tungnn.tutor.java.foundation.jdbc.extractor.model.DatabaseSchema;
import tungnn.tutor.java.foundation.jdbc.extractor.strategy.MetadataExtractStrategy.ExtractionOptions;

public interface MetadataExtractor {

    DatabaseSchema extract(Connection connection, String catalog, String schema, ExtractionOptions options);

    default DatabaseSchema extract(Connection connection, String catalog, String schema) {
        return extract(connection, catalog, schema, ExtractionOptions.defaultOptions());
    }
}
