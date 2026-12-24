package tungnn.tutor.java.foundation.jdbc.extractor.strategy;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tungnn.tutor.java.foundation.jdbc.extractor.model.DatabaseSchema;

public class OracleMetadataExtractStrategy extends AbstractMetadataExtractStrategy {

    @Override
    public boolean supports(String databaseType) {
        return databaseType != null && databaseType.toLowerCase(Locale.ROOT).contains("oracle");
    }

    @Override
    protected String normalizeIdentifier(String identifier) {
        return identifier == null ? null : identifier.toUpperCase(Locale.ROOT);
    }

    // Oracle JDBC streams LONG columns, so every query below selects its LONG column in a position
    // where it is read in select-list order

    @Override
    protected Map<String, DatabaseSchema.TableModel> extractTables(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {

        List<String> whitelist = normalizeWhitelist(options.tableWhiteList());
        String whitelistFilter = whitelist.isEmpty() ? "" : " AND %s IN (" + inPlaceholders(whitelist.size()) + ")";
        List<Object> params = new ArrayList<>();
        params.add(schema);
        params.addAll(whitelist);

        Map<String, TableHolder> tables = new LinkedHashMap<>();

        String sqlTables = """
            SELECT t.table_name, tc.comments
            FROM all_tables t
            LEFT JOIN all_tab_comments tc
                   ON tc.owner = t.owner AND tc.table_name = t.table_name
            WHERE t.owner = ?
            """ + whitelistFilter.formatted("t.table_name") + " ORDER BY t.table_name";

        queryRows(connection, sqlTables, params, rs -> {
            String tableName = rs.getString("table_name");
            TableHolder holder = tables.computeIfAbsent(tableName, TableHolder::new);
            holder.comment = getStringOrNull(rs, "comments");
        });

        if (tables.isEmpty()) {
            return Map.of();
        }

        String sqlColumns = """
            SELECT c.table_name, c.column_name, c.data_type,
                   c.data_length, c.data_precision, c.data_scale,
                   c.nullable, c.identity_column, c.column_id,
                   cc.comments, c.data_default
            FROM all_tab_cols c
            LEFT JOIN all_col_comments cc
                   ON cc.owner = c.owner AND cc.table_name = c.table_name AND cc.column_name = c.column_name
            WHERE c.owner = ? AND c.user_generated = 'YES'
            """ + whitelistFilter.formatted("c.table_name") + " ORDER BY c.table_name, c.column_id";

        queryRows(connection, sqlColumns, params, rs -> {
            String tableName = rs.getString("table_name");
            String columnName = rs.getString("column_name");
            String rawType = rs.getString("data_type");
            String length = getStringOrNull(rs, "data_length");
            String precision = getStringOrNull(rs, "data_precision");
            String scale = getStringOrNull(rs, "data_scale");
            boolean nullable = "Y".equalsIgnoreCase(rs.getString("nullable"));
            boolean identity = "YES".equalsIgnoreCase(rs.getString("identity_column"));
            String position = getStringOrNull(rs, "column_id");
            String comment = getStringOrNull(rs, "comments");
            String colDefault = getStringOrNull(rs, "data_default");

            TableHolder holder = tables.get(tableName);
            if (holder == null) return;

            holder.columns.put(
                    columnName,
                    new DatabaseSchema.ColumnModel(
                            columnName,
                            normalizeType(rawType),
                            rawType,
                            length,
                            precision,
                            scale,
                            nullable,
                            colDefault,
                            identity,
                            position,
                            comment));
        });

        fetchConstraints(connection, schema, tables);
        fetchIndexes(connection, schema, tables);

        Map<String, DatabaseSchema.TableModel> result = new LinkedHashMap<>();
        for (Map.Entry<String, TableHolder> entry : tables.entrySet()) {
            String tableName = entry.getKey();
            TableHolder holder = entry.getValue();

            DatabaseSchema.PrimaryKeyModel primaryKey = holder.primaryKeyHolder == null
                    ? null
                    : new DatabaseSchema.PrimaryKeyModel(holder.primaryKeyHolder.name, holder.primaryKeyHolder.columns);

            Map<String, DatabaseSchema.UniqueKeyModel> uniqueKeys = new LinkedHashMap<>();
            holder.uniqueKeyHolders.forEach(
                    (key, value) -> uniqueKeys.put(key, new DatabaseSchema.UniqueKeyModel(value.name, value.columns)));

            Map<String, DatabaseSchema.ForeignKeyModel> foreignKeys = new LinkedHashMap<>();
            holder.foreignKeyHolders.forEach((key, value) -> foreignKeys.put(
                    key,
                    new DatabaseSchema.ForeignKeyModel(
                            value.name,
                            value.columns,
                            value.foreignOwner,
                            value.foreignTable,
                            value.foreignColumns,
                            value.deleteRule,
                            "NO ACTION",
                            null)));

            Map<String, DatabaseSchema.IndexModel> indices = new LinkedHashMap<>();
            holder.indexHolders.forEach((key, value) -> indices.put(
                    key, new DatabaseSchema.IndexModel(value.name, value.type, value.isUnique, value.columns, null)));

            result.put(
                    tableName,
                    new DatabaseSchema.TableModel(
                            tableName,
                            null,
                            null,
                            null,
                            holder.comment,
                            holder.columns,
                            primaryKey,
                            foreignKeys,
                            uniqueKeys,
                            holder.checkConstraints,
                            indices));
        }
        return result;
    }

    private void fetchConstraints(Connection conn, String schema, Map<String, TableHolder> tables) throws SQLException {
        String sql = """
            SELECT c.search_condition,
                   c.constraint_name, c.constraint_type, c.table_name,
                   c.r_owner AS foreign_owner, r_c.table_name AS foreign_table_name,
                   c.delete_rule,
                   cc.column_name, r_cc.column_name AS foreign_column_name
            FROM all_constraints c
            LEFT JOIN all_constraints r_c ON c.r_owner = r_c.owner AND c.r_constraint_name = r_c.constraint_name
            LEFT JOIN all_cons_columns cc ON c.owner = cc.owner AND c.constraint_name = cc.constraint_name
            LEFT JOIN all_cons_columns r_cc ON r_c.owner = r_cc.owner AND r_c.constraint_name = r_cc.constraint_name AND cc.position = r_cc.position
            WHERE c.owner = ? AND c.constraint_type IN ('P', 'U', 'R', 'C')
            ORDER BY c.constraint_name, cc.position
            """;

        queryRows(conn, sql, List.of(schema), rs -> {
            // The LONG column (search_condition) comes first in the select list and must be read first
            String condition = getStringOrNull(rs, "search_condition");
            String constraintName = rs.getString("constraint_name");
            String conType = rs.getString("constraint_type");
            String tableName = rs.getString("table_name");
            String foreignOwner = getStringOrNull(rs, "foreign_owner");
            String foreignTable = getStringOrNull(rs, "foreign_table_name");
            String deleteRule = rs.getString("delete_rule");
            String colName = rs.getString("column_name");
            String foreignColumn = rs.getString("foreign_column_name");

            TableHolder holder = tables.get(tableName);
            if (holder == null) return;

            switch (conType) {
                case "P" -> {
                    if (holder.primaryKeyHolder == null) {
                        holder.primaryKeyHolder = new ConstraintHolder(constraintName);
                    }
                    if (colName != null) holder.primaryKeyHolder.columns.add(colName);
                }
                case "U" -> {
                    ConstraintHolder uk =
                            holder.uniqueKeyHolders.computeIfAbsent(constraintName, ConstraintHolder::new);
                    if (colName != null) uk.columns.add(colName);
                }
                case "R" -> {
                    ForeignKeyHolder fk =
                            holder.foreignKeyHolders.computeIfAbsent(constraintName, ForeignKeyHolder::new);
                    fk.foreignOwner = foreignOwner;
                    fk.foreignTable = foreignTable;
                    fk.deleteRule = deleteRule(deleteRule);
                    if (colName != null) fk.columns.add(colName);
                    if (foreignColumn != null) fk.foreignColumns.add(foreignColumn);
                }
                case "C" -> {
                    if (condition != null && !condition.toUpperCase(Locale.ROOT).endsWith("IS NOT NULL")) {
                        holder.checkConstraints.put(
                                constraintName, new DatabaseSchema.CheckConstraintModel(constraintName, condition));
                    }
                }
                default -> {}
            }
        });
    }

    private void fetchIndexes(Connection conn, String schema, Map<String, TableHolder> tables) throws SQLException {
        // column_expression is a LONG, so it is the last selected column and read last
        String sql = """
            SELECT i.index_name, i.table_name, i.uniqueness, i.index_type,
                   ic.column_name, ic.descend, ie.column_expression
            FROM all_indexes i
            JOIN all_ind_columns ic ON i.owner = ic.index_owner AND i.index_name = ic.index_name
            LEFT JOIN all_ind_expressions ie
                   ON ie.index_owner = ic.index_owner AND ie.index_name = ic.index_name
                  AND ie.column_position = ic.column_position
            WHERE i.owner = ? AND i.generated = 'N'
            ORDER BY i.index_name, ic.column_position
            """;

        queryRows(conn, sql, List.of(schema), rs -> {
            String indexName = rs.getString("index_name");
            String tableName = rs.getString("table_name");
            boolean isUnique = "UNIQUE".equalsIgnoreCase(rs.getString("uniqueness"));
            String indexType = normalizeType(rs.getString("index_type"));
            String colName = rs.getString("column_name");
            String order = rs.getString("descend");
            String expression = getStringOrNull(rs, "column_expression");

            TableHolder holder = tables.get(tableName);
            if (holder == null) return;

            IndexHolder index =
                    holder.indexHolders.computeIfAbsent(indexName, key -> new IndexHolder(key, indexType, isUnique));

            // Function-based indexes report a hidden SYS_NC column, the expression is the real definition
            String column = expression != null ? expression : colName;
            if (column != null) {
                index.columns.add(new DatabaseSchema.IndexModel.IndexColumn(column, order));
            }
        });
    }

    @Override
    protected Map<String, DatabaseSchema.ViewModel> extractViews(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {

        String sql = """
            SELECT v.view_name, v.text AS view_definition, vc.comments
            FROM all_views v
            LEFT JOIN all_tab_comments vc
                   ON vc.owner = v.owner AND vc.table_name = v.view_name
            WHERE v.owner = ?
            ORDER BY v.view_name
            """;

        Map<String, DatabaseSchema.ViewModel> views = new LinkedHashMap<>();
        queryRows(connection, sql, List.of(schema), rs -> {
            String viewName = rs.getString("view_name");
            String definition = getStringOrNull(rs, "view_definition");
            String comment = getStringOrNull(rs, "comments");
            views.put(viewName, new DatabaseSchema.ViewModel(viewName, definition, comment));
        });
        return views;
    }

    @Override
    protected Map<String, DatabaseSchema.RoutineModel> extractProcedures(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {
        return extractRoutines(connection, schema, "PROCEDURE");
    }

    @Override
    protected Map<String, DatabaseSchema.RoutineModel> extractFunctions(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {
        return extractRoutines(connection, schema, "FUNCTION");
    }

    private Map<String, DatabaseSchema.RoutineModel> extractRoutines(Connection conn, String schema, String routineType)
            throws SQLException {

        Map<String, StringBuilder> bodies = new LinkedHashMap<>();
        queryRows(
                conn,
                """
                SELECT name, text
                FROM all_source
                WHERE owner = ? AND type = ?
                ORDER BY name, line
                """,
                List.of(schema, routineType),
                rs -> bodies.computeIfAbsent(rs.getString("name"), key -> new StringBuilder())
                        .append(rs.getString("text")));

        // Standalone subprograms cannot be overloaded, so the name is unique; package members are skipped
        Map<String, List<DatabaseSchema.RoutineModel.ParameterModel>> parameters = new LinkedHashMap<>();
        Map<String, String> returnTypes = new LinkedHashMap<>();
        queryRows(conn, """
            SELECT object_name, argument_name, in_out, data_type, position
            FROM all_arguments
            WHERE owner = ? AND package_name IS NULL AND data_level = 0 AND data_type IS NOT NULL
            ORDER BY object_name, position
            """, List.of(schema), rs -> {
            String objectName = rs.getString("object_name");
            String argumentName = getStringOrNull(rs, "argument_name");
            String mode = getStringOrNull(rs, "in_out");
            String rawType = getStringOrNull(rs, "data_type");
            String position = getStringOrNull(rs, "position");
            if ("0".equals(position) && argumentName == null) {
                returnTypes.put(objectName, rawType);
                return;
            }
            parameters
                    .computeIfAbsent(objectName, key -> new ArrayList<>())
                    .add(new DatabaseSchema.RoutineModel.ParameterModel(
                            argumentName, mode, normalizeType(rawType), rawType, position));
        });

        Map<String, DatabaseSchema.RoutineModel> routines = new LinkedHashMap<>();
        queryRows(conn, """
            SELECT o.object_name, p.deterministic
            FROM all_objects o
            LEFT JOIN all_procedures p
                   ON p.owner = o.owner AND p.object_name = o.object_name AND p.procedure_name IS NULL
            WHERE o.owner = ? AND o.object_type = ?
            ORDER BY o.object_name
            """, List.of(schema, routineType), rs -> {
            String name = rs.getString("object_name");
            String returnType = returnTypes.get(name);
            StringBuilder body = bodies.get(name);
            routines.put(
                    name,
                    new DatabaseSchema.RoutineModel(
                            name,
                            routineType,
                            parameters.getOrDefault(name, List.of()),
                            returnType == null ? null : normalizeType(returnType),
                            returnType,
                            "YES".equalsIgnoreCase(rs.getString("deterministic")),
                            body == null ? null : body.toString(),
                            null));
        });
        return routines;
    }

    @Override
    protected Map<String, DatabaseSchema.TriggerModel> extractTriggers(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {

        String sql = """
            SELECT trigger_name, table_name, triggering_event, trigger_type, trigger_body
            FROM all_triggers
            WHERE owner = ?
            ORDER BY trigger_name
            """;

        Map<String, DatabaseSchema.TriggerModel> triggers = new LinkedHashMap<>();
        queryRows(connection, sql, List.of(schema), rs -> {
            String name = rs.getString("trigger_name");
            String table = getStringOrNull(rs, "table_name");
            String event = getStringOrNull(rs, "triggering_event");
            String timing = getStringOrNull(rs, "trigger_type");
            String body = getStringOrNull(rs, "trigger_body");
            triggers.put(name, new DatabaseSchema.TriggerModel(name, table, event, timing, body, null));
        });
        return triggers;
    }

    @Override
    protected Map<String, DatabaseSchema.SequenceModel> extractSequences(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {

        String sql = """
            SELECT sequence_name, min_value, max_value, increment_by, cycle_flag
            FROM all_sequences
            WHERE sequence_owner = ?
            ORDER BY sequence_name
            """;

        Map<String, DatabaseSchema.SequenceModel> sequences = new LinkedHashMap<>();
        queryRows(connection, sql, List.of(schema), rs -> {
            String seqName = rs.getString("sequence_name");
            // all_sequences only exposes last_number, which is the current position and not the start value
            sequences.put(
                    seqName,
                    new DatabaseSchema.SequenceModel(
                            seqName,
                            "NUMBER",
                            null,
                            getStringOrNull(rs, "increment_by"),
                            getStringOrNull(rs, "min_value"),
                            getStringOrNull(rs, "max_value"),
                            "Y".equalsIgnoreCase(rs.getString("cycle_flag")),
                            null));
        });
        return sequences;
    }

    @Override
    protected Map<String, DatabaseSchema.CustomTypeModel> extractCustomTypes(
            Connection connection, String schema, ExtractionOptions options) {
        return Map.of();
    }

    static String deleteRule(String rule) {
        if (rule == null) return "NO ACTION";
        return switch (rule.toUpperCase(Locale.ROOT)) {
            case "CASCADE" -> "CASCADE";
            case "SET NULL" -> "SET NULL";
            default -> "NO ACTION";
        };
    }

    private static class ConstraintHolder {
        final String name;
        final List<String> columns = new ArrayList<>();

        ConstraintHolder(String name) {
            this.name = name;
        }
    }

    private static class ForeignKeyHolder {
        final String name;
        final List<String> columns = new ArrayList<>();
        final List<String> foreignColumns = new ArrayList<>();
        String foreignOwner;
        String foreignTable;
        String deleteRule = "NO ACTION";

        ForeignKeyHolder(String name) {
            this.name = name;
        }
    }

    private static class IndexHolder {
        final String name;
        final String type;
        final boolean isUnique;
        final List<DatabaseSchema.IndexModel.IndexColumn> columns = new ArrayList<>();

        IndexHolder(String name, String type, boolean isUnique) {
            this.name = name;
            this.type = type;
            this.isUnique = isUnique;
        }
    }

    private static class TableHolder {
        final String tableName;
        final Map<String, DatabaseSchema.ColumnModel> columns = new LinkedHashMap<>();
        final Map<String, ConstraintHolder> uniqueKeyHolders = new LinkedHashMap<>();
        final Map<String, ForeignKeyHolder> foreignKeyHolders = new LinkedHashMap<>();
        final Map<String, DatabaseSchema.CheckConstraintModel> checkConstraints = new LinkedHashMap<>();
        final Map<String, IndexHolder> indexHolders = new LinkedHashMap<>();
        ConstraintHolder primaryKeyHolder;
        String comment;

        TableHolder(String tableName) {
            this.tableName = tableName;
        }
    }
}
