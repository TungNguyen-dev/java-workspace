package tungnn.tutor.java.foundation.jdbc.extractor.strategy;

import java.sql.Array;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tungnn.tutor.java.foundation.jdbc.extractor.model.DatabaseSchema;

public class PostgresMetadataExtractStrategy extends AbstractMetadataExtractStrategy {

    @Override
    public boolean supports(String databaseType) {
        return databaseType != null && databaseType.toLowerCase(Locale.ROOT).contains("postgres");
    }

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
            SELECT c.relname AS table_name, obj_description(c.oid, 'pg_class') AS description
            FROM pg_class c
            JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE n.nspname = ? AND c.relkind IN ('r', 'p')
            """ + whitelistFilter.formatted("c.relname") + " ORDER BY c.relname";

        queryRows(connection, sqlTables, params, rs -> {
            TableHolder holder = tables.computeIfAbsent(rs.getString("table_name"), TableHolder::new);
            holder.comment = getStringOrNull(rs, "description");
        });

        if (tables.isEmpty()) {
            return Map.of();
        }

        String sqlColumns =
                """
                    SELECT c.table_name, c.column_name, c.data_type, c.udt_name,
                           format_type(to_regtype(format('%I.%I', c.udt_schema, c.udt_name)), NULL) AS full_type,
                           c.character_maximum_length, c.numeric_precision, c.numeric_scale,
                           c.is_nullable, c.column_default, c.is_identity, c.ordinal_position,
                           col_description(format('%I.%I', c.table_schema, c.table_name)::regclass, c.ordinal_position) AS description
                    FROM information_schema.columns c
                    JOIN information_schema.tables t
                      ON c.table_catalog = t.table_catalog
                     AND c.table_schema = t.table_schema
                     AND c.table_name = t.table_name
                    WHERE c.table_schema = ? AND t.table_type = 'BASE TABLE'
                    """ + whitelistFilter.formatted("c.table_name") + " ORDER BY c.table_name, c.ordinal_position";

        queryRows(connection, sqlColumns, params, rs -> {
            TableHolder holder = tables.get(rs.getString("table_name"));
            if (holder == null) return;

            String displayRawType = displayType(rs);

            String colDefault = getStringOrNull(rs, "column_default");
            boolean isIdentity = "YES".equalsIgnoreCase(rs.getString("is_identity"))
                    || (colDefault != null
                            && colDefault.toLowerCase(Locale.ROOT).contains("nextval("));

            var col = new DatabaseSchema.ColumnModel(
                    rs.getString("column_name"),
                    normalizeType(displayRawType),
                    displayRawType,
                    getStringOrNull(rs, "character_maximum_length"),
                    getStringOrNull(rs, "numeric_precision"),
                    getStringOrNull(rs, "numeric_scale"),
                    "YES".equalsIgnoreCase(rs.getString("is_nullable")),
                    colDefault,
                    isIdentity,
                    getStringOrNull(rs, "ordinal_position"),
                    getStringOrNull(rs, "description"));
            holder.columns.put(col.name(), col);
        });

        fetchConstraints(connection, schema, tables);
        fetchIndexes(connection, schema, tables);

        Map<String, DatabaseSchema.TableModel> result = new LinkedHashMap<>();
        tables.forEach((tableName, holder) -> result.put(
                tableName,
                new DatabaseSchema.TableModel(
                        tableName,
                        null,
                        null,
                        null,
                        holder.comment,
                        holder.columns,
                        holder.primaryKey,
                        holder.foreignKeys,
                        holder.uniqueKeys,
                        holder.checkConstraints,
                        holder.indices)));
        return result;
    }

    private void fetchConstraints(Connection conn, String schema, Map<String, TableHolder> tables) throws SQLException {
        String sql = """
            SELECT con.conname AS constraint_name,
                   con.contype AS constraint_type,
                   rel.relname AS table_name,
                   fnsp.nspname AS foreign_table_schema,
                   frel.relname AS foreign_table_name,
                   pg_get_constraintdef(con.oid) AS constraint_def,
                   con.confdeltype AS delete_rule,
                   con.confupdtype AS update_rule,
                   (
                     SELECT array_agg(att.attname ORDER BY u.ord)
                     FROM unnest(con.conkey) WITH ORDINALITY AS u(attnum, ord)
                     JOIN pg_attribute att ON att.attrelid = con.conrelid AND att.attnum = u.attnum
                   ) AS column_names,
                   (
                     SELECT array_agg(att.attname ORDER BY u.ord)
                     FROM unnest(con.confkey) WITH ORDINALITY AS u(attnum, ord)
                     JOIN pg_attribute att ON att.attrelid = con.confrelid AND att.attnum = u.attnum
                   ) AS foreign_column_names
            FROM pg_constraint con
            JOIN pg_class rel ON rel.oid = con.conrelid
            JOIN pg_namespace nsp ON nsp.oid = rel.relnamespace
            LEFT JOIN pg_class frel ON frel.oid = con.confrelid
            LEFT JOIN pg_namespace fnsp ON fnsp.oid = frel.relnamespace
            WHERE nsp.nspname = ?
            ORDER BY rel.relname, con.conname
            """;

        queryRows(conn, sql, List.of(schema), rs -> {
            TableHolder holder = tables.get(rs.getString("table_name"));
            if (holder == null) return;

            String constraintName = rs.getString("constraint_name");

            switch (rs.getString("constraint_type")) {
                case "p" ->
                    holder.primaryKey = new DatabaseSchema.PrimaryKeyModel(
                            constraintName, toStringList(rs.getArray("column_names")));
                case "u" ->
                    holder.uniqueKeys.put(
                            constraintName,
                            new DatabaseSchema.UniqueKeyModel(
                                    constraintName, toStringList(rs.getArray("column_names"))));
                case "f" ->
                    holder.foreignKeys.put(
                            constraintName,
                            new DatabaseSchema.ForeignKeyModel(
                                    constraintName,
                                    toStringList(rs.getArray("column_names")),
                                    getStringOrNull(rs, "foreign_table_schema"),
                                    getStringOrNull(rs, "foreign_table_name"),
                                    toStringList(rs.getArray("foreign_column_names")),
                                    cascadeRule(rs.getString("delete_rule")),
                                    cascadeRule(rs.getString("update_rule")),
                                    null));
                case "c" ->
                    holder.checkConstraints.put(
                            constraintName,
                            new DatabaseSchema.CheckConstraintModel(
                                    constraintName, checkPredicate(getStringOrNull(rs, "constraint_def"))));
                default -> {}
            }
        });
    }

    private void fetchIndexes(Connection conn, String schema, Map<String, TableHolder> tables) throws SQLException {
        // Each key column is read on its own: parsing pg_get_indexdef text breaks on INCLUDE, WHERE and expressions
        String sql = """
            SELECT i.relname AS index_name,
                   t.relname AS table_name,
                   idx.indisunique AS is_unique,
                   am.amname AS index_type,
                   obj_description(i.oid, 'pg_class') AS description,
                   pg_get_indexdef(idx.indexrelid, k.ord::int, true) AS column_expr,
                   (idx.indoption[k.ord - 1] & 1) <> 0 AS is_desc
            FROM pg_index idx
            JOIN pg_class i ON i.oid = idx.indexrelid
            JOIN pg_class t ON t.oid = idx.indrelid
            JOIN pg_namespace n ON n.oid = t.relnamespace
            JOIN pg_am am ON am.oid = i.relam
            CROSS JOIN LATERAL generate_series(1, idx.indnkeyatts::int) AS k(ord)
            WHERE n.nspname = ? AND NOT idx.indisprimary
            ORDER BY t.relname, i.relname, k.ord
            """;

        Map<String, IndexHolder> indexes = new LinkedHashMap<>();
        queryRows(conn, sql, List.of(schema), rs -> {
            String tableName = rs.getString("table_name");
            if (!tables.containsKey(tableName)) return;

            String indexName = rs.getString("index_name");
            String indexType = normalizeType(rs.getString("index_type"));
            boolean unique = rs.getBoolean("is_unique");
            String comment = getStringOrNull(rs, "description");
            IndexHolder index = indexes.computeIfAbsent(
                    tableName + '\u0000' + indexName,
                    key -> new IndexHolder(tableName, indexName, indexType, unique, comment));
            index.columns.add(new DatabaseSchema.IndexModel.IndexColumn(
                    rs.getString("column_expr"), rs.getBoolean("is_desc") ? "DESC" : "ASC"));
        });

        indexes.values()
                .forEach(index -> tables.get(index.tableName)
                        .indices
                        .put(
                                index.name,
                                new DatabaseSchema.IndexModel(
                                        index.name, index.type, index.unique, index.columns, index.comment)));
    }

    @Override
    protected Map<String, DatabaseSchema.ViewModel> extractViews(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {

        String sql = """
            SELECT c.relname AS view_name,
                   pg_get_viewdef(c.oid, true) AS view_definition,
                   obj_description(c.oid, 'pg_class') AS description
            FROM pg_class c
            JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE n.nspname = ? AND c.relkind IN ('v', 'm')
            ORDER BY c.relname
            """;

        Map<String, DatabaseSchema.ViewModel> views = new LinkedHashMap<>();
        queryRows(connection, sql, List.of(schema), rs -> {
            String viewName = rs.getString("view_name");
            views.put(
                    viewName,
                    new DatabaseSchema.ViewModel(
                            viewName, getStringOrNull(rs, "view_definition"), getStringOrNull(rs, "description")));
        });
        return views;
    }

    @Override
    protected Map<String, DatabaseSchema.RoutineModel> extractProcedures(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {
        return extractRoutines(connection, schema, "PROCEDURE", "p");
    }

    @Override
    protected Map<String, DatabaseSchema.RoutineModel> extractFunctions(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {
        return extractRoutines(connection, schema, "FUNCTION", "f");
    }

    private Map<String, DatabaseSchema.RoutineModel> extractRoutines(
            Connection conn, String schema, String routineType, String prokind) throws SQLException {

        String sqlParams = """
            SELECT p.oid::regprocedure::text AS routine_key,
                   pa.parameter_name, pa.parameter_mode, pa.data_type, pa.udt_name, pa.ordinal_position,
                   format_type(to_regtype(format('%I.%I', pa.udt_schema, pa.udt_name)), NULL) AS full_type
            FROM pg_proc p
            JOIN pg_namespace n ON n.oid = p.pronamespace
            JOIN information_schema.parameters pa
              ON pa.specific_schema = n.nspname AND pa.specific_name = p.proname || '_' || p.oid
            WHERE n.nspname = ? AND p.prokind = ?
            ORDER BY routine_key, pa.ordinal_position
            """;

        Map<String, List<DatabaseSchema.RoutineModel.ParameterModel>> parameters = new LinkedHashMap<>();
        queryRows(conn, sqlParams, List.of(schema, prokind), rs -> {
            String displayRawType = displayType(rs);
            parameters
                    .computeIfAbsent(rs.getString("routine_key"), key -> new ArrayList<>())
                    .add(new DatabaseSchema.RoutineModel.ParameterModel(
                            getStringOrNull(rs, "parameter_name"),
                            getStringOrNull(rs, "parameter_mode"),
                            normalizeType(displayRawType),
                            displayRawType,
                            getStringOrNull(rs, "ordinal_position")));
        });

        // Overloads share proname, so the signature is the only unique key
        String sql = """
            SELECT p.oid::regprocedure::text AS routine_key,
                   p.proname AS routine_name,
                   pg_get_functiondef(p.oid) AS definition,
                   pg_get_function_result(p.oid) AS return_type,
                   obj_description(p.oid, 'pg_proc') AS description,
                   p.provolatile AS volatility
            FROM pg_proc p
            JOIN pg_namespace n ON n.oid = p.pronamespace
            WHERE n.nspname = ? AND p.prokind = ?
              AND NOT EXISTS (
                SELECT 1 FROM pg_depend d
                WHERE d.classid = 'pg_proc'::regclass AND d.objid = p.oid AND d.deptype = 'e')
            ORDER BY routine_key
            """;

        Map<String, DatabaseSchema.RoutineModel> routines = new LinkedHashMap<>();
        queryRows(conn, sql, List.of(schema, prokind), rs -> {
            String key = rs.getString("routine_key");
            String rawReturnType = getStringOrNull(rs, "return_type");
            routines.put(
                    key,
                    new DatabaseSchema.RoutineModel(
                            rs.getString("routine_name"),
                            routineType,
                            parameters.getOrDefault(key, List.of()),
                            returnType(rawReturnType),
                            rawReturnType,
                            "i".equalsIgnoreCase(rs.getString("volatility")),
                            getStringOrNull(rs, "definition"),
                            getStringOrNull(rs, "description")));
        });
        return routines;
    }

    @Override
    protected Map<String, DatabaseSchema.TriggerModel> extractTriggers(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {

        String sql = """
            SELECT trg.tgname AS trigger_name,
                   tbl.relname AS table_name,
                   pg_get_triggerdef(trg.oid) AS definition,
                   trg.tgtype,
                   obj_description(trg.oid, 'pg_trigger') AS description
            FROM pg_trigger trg
            JOIN pg_class tbl ON tbl.oid = trg.tgrelid
            JOIN pg_namespace nsp ON nsp.oid = tbl.relnamespace
            WHERE nsp.nspname = ? AND NOT trg.tgisinternal
            ORDER BY tbl.relname, trg.tgname
            """;

        Map<String, DatabaseSchema.TriggerModel> triggers = new LinkedHashMap<>();
        queryRows(connection, sql, List.of(schema), rs -> {
            String name = rs.getString("trigger_name");
            String table = rs.getString("table_name");
            int tgtype = rs.getInt("tgtype");
            // Trigger names are only unique per table
            triggers.put(
                    table + "." + name,
                    new DatabaseSchema.TriggerModel(
                            name,
                            table,
                            triggerEvent(tgtype),
                            triggerTiming(tgtype),
                            getStringOrNull(rs, "definition"),
                            getStringOrNull(rs, "description")));
        });
        return triggers;
    }

    @Override
    protected Map<String, DatabaseSchema.SequenceModel> extractSequences(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {

        String sql = """
            SELECT sequence_name, data_type, start_value, minimum_value, maximum_value, increment, cycle_option
            FROM information_schema.sequences
            WHERE sequence_schema = ?
            ORDER BY sequence_name
            """;

        Map<String, DatabaseSchema.SequenceModel> sequences = new LinkedHashMap<>();
        queryRows(connection, sql, List.of(schema), rs -> {
            String seqName = rs.getString("sequence_name");
            sequences.put(
                    seqName,
                    new DatabaseSchema.SequenceModel(
                            seqName,
                            normalizeType(getStringOrNull(rs, "data_type")),
                            getStringOrNull(rs, "start_value"),
                            getStringOrNull(rs, "increment"),
                            getStringOrNull(rs, "minimum_value"),
                            getStringOrNull(rs, "maximum_value"),
                            "YES".equalsIgnoreCase(rs.getString("cycle_option")),
                            null));
        });
        return sequences;
    }

    @Override
    protected Map<String, DatabaseSchema.CustomTypeModel> extractCustomTypes(
            Connection connection, String schema, ExtractionOptions options) throws SQLException {

        String sql = """
            SELECT t.typname AS type_name,
                   array_agg(e.enumlabel ORDER BY e.enumsortorder) AS enum_values
            FROM pg_type t
            JOIN pg_enum e ON t.oid = e.enumtypid
            JOIN pg_namespace n ON n.oid = t.typnamespace
            WHERE n.nspname = ?
            GROUP BY t.typname
            ORDER BY t.typname
            """;

        Map<String, DatabaseSchema.CustomTypeModel> types = new LinkedHashMap<>();
        queryRows(connection, sql, List.of(schema), rs -> {
            String typeName = rs.getString("type_name");
            types.put(
                    typeName,
                    new DatabaseSchema.CustomTypeModel(
                            typeName, "ENUM", toStringList(rs.getArray("enum_values")), null, null));
        });
        return types;
    }

    private static String displayType(ResultSet rs) throws SQLException {
        String type = rs.getString("data_type");
        if ("ARRAY".equalsIgnoreCase(type)) return rs.getString("full_type");
        return "USER-DEFINED".equalsIgnoreCase(type) ? rs.getString("udt_name") : type;
    }

    private String returnType(String rawType) {
        if (rawType == null) return null;
        // TABLE(...) carries column names whose letter case must be kept
        return rawType.startsWith("TABLE(") ? rawType : normalizeType(rawType);
    }

    static String triggerTiming(int tgtype) {
        if ((tgtype & (1 << 1)) != 0) return "BEFORE";
        if ((tgtype & (1 << 6)) != 0) return "INSTEAD OF";
        return "AFTER";
    }

    static String triggerEvent(int tgtype) {
        List<String> events = new ArrayList<>();
        if ((tgtype & (1 << 2)) != 0) events.add("INSERT");
        if ((tgtype & (1 << 4)) != 0) events.add("UPDATE");
        if ((tgtype & (1 << 3)) != 0) events.add("DELETE");
        if ((tgtype & (1 << 5)) != 0) events.add("TRUNCATE");
        return String.join(" OR ", events);
    }

    static String cascadeRule(String code) {
        if (code == null) return "NO ACTION";
        return switch (code.toLowerCase(Locale.ROOT)) {
            case "c" -> "CASCADE";
            case "n" -> "SET NULL";
            case "d" -> "SET DEFAULT";
            case "r" -> "RESTRICT";
            default -> "NO ACTION";
        };
    }

    static String checkPredicate(String constraintDef) {
        if (constraintDef != null && constraintDef.toUpperCase(Locale.ROOT).startsWith("CHECK ")) {
            return constraintDef.substring(6);
        }
        return constraintDef;
    }

    private static List<String> toStringList(Array sqlArray) throws SQLException {
        if (sqlArray == null) return List.of();
        Object[] values = (Object[]) sqlArray.getArray();
        List<String> list = new ArrayList<>(values.length);
        for (Object value : values) {
            if (value != null) list.add(value.toString());
        }
        return list;
    }

    private static class IndexHolder {
        final String tableName;
        final String name;
        final String type;
        final boolean unique;
        final String comment;
        final List<DatabaseSchema.IndexModel.IndexColumn> columns = new ArrayList<>();

        IndexHolder(String tableName, String name, String type, boolean unique, String comment) {
            this.tableName = tableName;
            this.name = name;
            this.type = type;
            this.unique = unique;
            this.comment = comment;
        }
    }

    private static class TableHolder {
        final String tableName;
        final Map<String, DatabaseSchema.ColumnModel> columns = new LinkedHashMap<>();
        final Map<String, DatabaseSchema.ForeignKeyModel> foreignKeys = new LinkedHashMap<>();
        final Map<String, DatabaseSchema.UniqueKeyModel> uniqueKeys = new LinkedHashMap<>();
        final Map<String, DatabaseSchema.CheckConstraintModel> checkConstraints = new LinkedHashMap<>();
        final Map<String, DatabaseSchema.IndexModel> indices = new LinkedHashMap<>();
        DatabaseSchema.PrimaryKeyModel primaryKey;
        String comment;

        TableHolder(String tableName) {
            this.tableName = tableName;
        }
    }
}
