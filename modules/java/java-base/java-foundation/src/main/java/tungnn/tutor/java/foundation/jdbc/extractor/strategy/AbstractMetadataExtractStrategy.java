package tungnn.tutor.java.foundation.jdbc.extractor.strategy;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import tungnn.tutor.java.foundation.jdbc.extractor.MetadataExtractionException;
import tungnn.tutor.java.foundation.jdbc.extractor.model.DatabaseSchema;

public abstract class AbstractMetadataExtractStrategy implements MetadataExtractStrategy {

    @Override
    public DatabaseSchema extract(Connection connection, String catalog, String schema, ExtractionOptions options) {
        Objects.requireNonNull(connection, "connection must not be null");
        ExtractionOptions effectiveOptions = (options != null) ? options : ExtractionOptions.defaultOptions();

        try {
            if (connection.isClosed()) {
                throw new MetadataExtractionException("JDBC connection must be open");
            }

            DatabaseMetaData dbMetaData = connection.getMetaData();

            // Fall back to the connection's catalog / schema if none is given
            String resolvedCatalog = resolveCatalog(connection, catalog);
            String resolvedSchema = normalizeIdentifier(resolveSchema(connection, schema));
            if (resolvedSchema == null || resolvedSchema.isBlank()) {
                throw new MetadataExtractionException("Schema is not given and the connection has no current schema");
            }

            // Without this check a wrong name or letter case silently yields an empty schema
            if (!schemaExists(dbMetaData, resolvedSchema)) {
                throw new MetadataExtractionException("Schema not found: " + resolvedSchema);
            }

            var meta = new DatabaseSchema.SchemaMeta(
                    resolvedCatalog,
                    resolvedSchema,
                    dbMetaData.getDatabaseProductName(),
                    dbMetaData.getDatabaseProductVersion(),
                    Instant.now());

            // Executing sequentially to prevent concurrent access issues on JDBC Connection
            Map<String, DatabaseSchema.TableModel> tables = effectiveOptions.includeTables()
                    ? safeExtract("Tables", () -> extractTables(connection, resolvedSchema, effectiveOptions))
                    : Map.of();

            Map<String, DatabaseSchema.ViewModel> views = effectiveOptions.includeViews()
                    ? safeExtract("Views", () -> extractViews(connection, resolvedSchema, effectiveOptions))
                    : Map.of();

            Map<String, DatabaseSchema.RoutineModel> procedures = effectiveOptions.includeProcedures()
                    ? safeExtract("Procedures", () -> extractProcedures(connection, resolvedSchema, effectiveOptions))
                    : Map.of();

            Map<String, DatabaseSchema.RoutineModel> functions = effectiveOptions.includeProcedures()
                    ? safeExtract("Functions", () -> extractFunctions(connection, resolvedSchema, effectiveOptions))
                    : Map.of();

            Map<String, DatabaseSchema.TriggerModel> triggers = effectiveOptions.includeTriggers()
                    ? safeExtract("Triggers", () -> extractTriggers(connection, resolvedSchema, effectiveOptions))
                    : Map.of();

            Map<String, DatabaseSchema.SequenceModel> sequences = effectiveOptions.includeSequences()
                    ? safeExtract("Sequences", () -> extractSequences(connection, resolvedSchema, effectiveOptions))
                    : Map.of();

            Map<String, DatabaseSchema.CustomTypeModel> customTypes = effectiveOptions.includeCustomTypes()
                    ? safeExtract("CustomTypes", () -> extractCustomTypes(connection, resolvedSchema, effectiveOptions))
                    : Map.of();

            return new DatabaseSchema(meta, tables, views, procedures, functions, triggers, sequences, customTypes);

        } catch (SQLException e) {
            throw new MetadataExtractionException("Failed to access database metadata: " + e.getMessage(), e);
        }
    }

    protected abstract Map<String, DatabaseSchema.TableModel> extractTables(
            Connection connection, String schema, ExtractionOptions options) throws SQLException;

    protected abstract Map<String, DatabaseSchema.ViewModel> extractViews(
            Connection connection, String schema, ExtractionOptions options) throws SQLException;

    protected abstract Map<String, DatabaseSchema.RoutineModel> extractProcedures(
            Connection connection, String schema, ExtractionOptions options) throws SQLException;

    protected abstract Map<String, DatabaseSchema.RoutineModel> extractFunctions(
            Connection connection, String schema, ExtractionOptions options) throws SQLException;

    protected abstract Map<String, DatabaseSchema.TriggerModel> extractTriggers(
            Connection connection, String schema, ExtractionOptions options) throws SQLException;

    protected abstract Map<String, DatabaseSchema.SequenceModel> extractSequences(
            Connection connection, String schema, ExtractionOptions options) throws SQLException;

    protected abstract Map<String, DatabaseSchema.CustomTypeModel> extractCustomTypes(
            Connection connection, String schema, ExtractionOptions options) throws SQLException;

    // Postgres folds unquoted identifiers to lower case and compares case-sensitively, Oracle folds to upper case
    protected String normalizeIdentifier(String identifier) {
        return identifier;
    }

    protected List<String> normalizeWhitelist(List<String> list) {
        if (list == null || list.isEmpty()) return List.of();
        List<String> res = new ArrayList<>();
        for (String s : list) {
            if (s != null && !s.isBlank()) {
                res.add(normalizeIdentifier(s.strip()));
            }
        }
        return res;
    }

    protected static String inPlaceholders(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    protected void queryRows(Connection conn, String sql, List<?> params, RowConsumer consumer) throws SQLException {
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) {
                pstmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    consumer.accept(rs);
                }
            }
        }
    }

    protected String getStringOrNull(ResultSet rs, String colName) throws SQLException {
        String val = rs.getString(colName);
        return rs.wasNull() ? null : val;
    }

    protected String normalizeType(String rawType) {
        if (rawType == null || rawType.isBlank()) return "UNKNOWN";
        return rawType.toUpperCase(Locale.ROOT).trim();
    }

    private <V> Map<String, V> safeExtract(String taskName, SqlSupplier<Map<String, V>> supplier) {
        try {
            Map<String, V> result = supplier.get();
            return result != null ? result : Map.of();
        } catch (SQLException e) {
            throw new MetadataExtractionException("Failed to extract " + taskName + ": " + e.getMessage(), e);
        }
    }

    private boolean schemaExists(DatabaseMetaData metaData, String schema) throws SQLException {
        // getSchemas(catalog, pattern) would treat "_" and "%" in the name as wildcards
        try (ResultSet rs = metaData.getSchemas()) {
            while (rs.next()) {
                if (schema.equals(rs.getString("TABLE_SCHEM"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private String resolveCatalog(Connection connection, String catalog) {
        if (catalog != null && !catalog.isBlank()) {
            return catalog;
        }
        try {
            return connection.getCatalog();
        } catch (SQLException ignored) {
            return null;
        }
    }

    private String resolveSchema(Connection connection, String schema) {
        if (schema != null && !schema.isBlank()) {
            return schema;
        }
        try {
            return connection.getSchema();
        } catch (SQLException ignored) {
            return null;
        }
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws SQLException;
    }

    @FunctionalInterface
    protected interface RowConsumer {
        void accept(ResultSet rs) throws SQLException;
    }
}
