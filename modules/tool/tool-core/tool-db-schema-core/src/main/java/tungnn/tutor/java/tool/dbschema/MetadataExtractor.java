package tungnn.tutor.java.tool.dbschema;

import java.sql.Connection;
import tungnn.tutor.java.tool.dbschema.model.DatabaseSchema;
import tungnn.tutor.java.tool.dbschema.strategy.MetadataExtractStrategy.ExtractionOptions;

public interface MetadataExtractor {

    DatabaseSchema extract(Connection connection, String catalog, String schema, ExtractionOptions options);

    default DatabaseSchema extract(Connection connection, String catalog, String schema) {
        return extract(connection, catalog, schema, ExtractionOptions.defaultOptions());
    }
}
