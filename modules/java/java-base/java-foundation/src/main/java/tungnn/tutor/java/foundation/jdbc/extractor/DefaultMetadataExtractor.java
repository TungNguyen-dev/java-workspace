package tungnn.tutor.java.foundation.jdbc.extractor;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import tungnn.tutor.java.foundation.jdbc.extractor.model.DatabaseSchema;
import tungnn.tutor.java.foundation.jdbc.extractor.strategy.MetadataExtractStrategy;
import tungnn.tutor.java.foundation.jdbc.extractor.strategy.MetadataExtractStrategy.ExtractionOptions;
import tungnn.tutor.java.foundation.jdbc.extractor.strategy.OracleMetadataExtractStrategy;
import tungnn.tutor.java.foundation.jdbc.extractor.strategy.PostgresMetadataExtractStrategy;

public class DefaultMetadataExtractor implements MetadataExtractor {

    private final List<MetadataExtractStrategy> strategies = new CopyOnWriteArrayList<>();

    public DefaultMetadataExtractor() {
        this.strategies.add(new PostgresMetadataExtractStrategy());
        this.strategies.add(new OracleMetadataExtractStrategy());
    }

    public DefaultMetadataExtractor(List<MetadataExtractStrategy> customStrategies) {
        this();
        if (customStrategies != null) {
            // Custom strategies go first so they can override the built-in ones
            customStrategies.reversed().stream().filter(Objects::nonNull).forEach(this.strategies::addFirst);
        }
    }

    public void registerStrategy(MetadataExtractStrategy strategy) {
        if (strategy != null) {
            // Put the new strategy at the head of the list so it overrides the default one
            this.strategies.addFirst(strategy);
        }
    }

    @Override
    public DatabaseSchema extract(Connection connection, String catalog, String schema, ExtractionOptions options) {
        Objects.requireNonNull(connection, "Connection must not be null");
        ExtractionOptions effectiveOptions = options != null ? options : ExtractionOptions.defaultOptions();

        try {
            String dbProductName = connection.getMetaData().getDatabaseProductName();
            return resolveStrategy(dbProductName).extract(connection, catalog, schema, effectiveOptions);
        } catch (SQLException e) {
            throw new MetadataExtractionException("Failed to extract database metadata: " + e.getMessage(), e);
        }
    }

    private MetadataExtractStrategy resolveStrategy(String dbProductName) {
        return strategies.stream()
                .filter(s -> s.supports(dbProductName))
                .findFirst()
                .orElseThrow(() -> new UnsupportedOperationException(
                        "No MetadataExtractStrategy found for database engine: " + dbProductName));
    }
}
