package tungnn.tutor.java.foundation.jdbc.extractor.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import tungnn.tutor.java.foundation.collection.CollectionUtils;
import tungnn.tutor.java.foundation.collection.MapUtils;

public record DatabaseSchema(
        SchemaMeta meta,
        Map<String, TableModel> tables,
        Map<String, ViewModel> views,
        Map<String, RoutineModel> procedures,
        Map<String, RoutineModel> functions,
        Map<String, TriggerModel> triggers,
        Map<String, SequenceModel> sequences,
        Map<String, CustomTypeModel> customTypes) {

    public DatabaseSchema {
        tables = MapUtils.unmodifiableCopy(tables);
        views = MapUtils.unmodifiableCopy(views);
        procedures = MapUtils.unmodifiableCopy(procedures);
        functions = MapUtils.unmodifiableCopy(functions);
        triggers = MapUtils.unmodifiableCopy(triggers);
        sequences = MapUtils.unmodifiableCopy(sequences);
        customTypes = MapUtils.unmodifiableCopy(customTypes);
    }

    // =========================================================================
    // 1. Metadata
    // =========================================================================

    public record SchemaMeta(
            String databaseName, String schemaName, String engineName, String engineVersion, Instant extractedAt) {}

    // =========================================================================
    // 2. Table & Related Sub-models
    // =========================================================================

    public record TableModel(
            String name,
            String engine,
            String collation,
            String charset,
            String comment,
            Map<String, ColumnModel> columns,
            PrimaryKeyModel primaryKey,
            Map<String, ForeignKeyModel> foreignKeys,
            Map<String, UniqueKeyModel> uniqueKeys,
            Map<String, CheckConstraintModel> checkConstraints,
            Map<String, IndexModel> indexes) {

        public TableModel {
            columns = MapUtils.unmodifiableCopy(columns);
            foreignKeys = MapUtils.unmodifiableCopy(foreignKeys);
            uniqueKeys = MapUtils.unmodifiableCopy(uniqueKeys);
            checkConstraints = MapUtils.unmodifiableCopy(checkConstraints);
            indexes = MapUtils.unmodifiableCopy(indexes);
        }
    }

    public record ColumnModel(
            String name,
            String dataType,
            String rawType,
            String length,
            String precision,
            String scale,
            boolean isNullable,
            String defaultValue,
            boolean isAutoIncrement,
            String ordinalPosition,
            String comment) {}

    // =========================================================================
    // 3. Constraints & Indexes
    // =========================================================================

    public record PrimaryKeyModel(String name, List<String> columns) {

        public PrimaryKeyModel {
            columns = CollectionUtils.unmodifiableCopy(columns);
        }
    }

    public record UniqueKeyModel(String name, List<String> columns) {

        public UniqueKeyModel {
            columns = CollectionUtils.unmodifiableCopy(columns);
        }
    }

    public record CheckConstraintModel(String name, String predicateExpression) {}

    public record ForeignKeyModel(
            String name,
            List<String> columns,
            String referencedSchema,
            String referencedTable,
            List<String> referencedColumns,
            String onDelete,
            String onUpdate,
            String comment) {

        public ForeignKeyModel {
            columns = CollectionUtils.unmodifiableCopy(columns);
            referencedColumns = CollectionUtils.unmodifiableCopy(referencedColumns);
        }
    }

    public record IndexModel(String name, String type, boolean isUnique, List<IndexColumn> columns, String comment) {

        public IndexModel {
            columns = CollectionUtils.unmodifiableCopy(columns);
        }

        public record IndexColumn(String name, String order) {}
    }

    // =========================================================================
    // 4. Views & Programmable Objects
    // =========================================================================

    public record ViewModel(String name, String queryDefinition, String comment) {}

    public record RoutineModel(
            String name,
            String type,
            List<ParameterModel> parameters,
            String returnType,
            String rawReturnType,
            boolean isDeterministic,
            String routineBody,
            String comment) {

        public RoutineModel {
            parameters = CollectionUtils.unmodifiableCopy(parameters);
        }

        public record ParameterModel(
                String name, String mode, String dataType, String rawType, String ordinalPosition) {}
    }

    public record TriggerModel(
            String name, String targetTable, String event, String timing, String definition, String comment) {}

    // =========================================================================
    // 5. Types & Sequences
    // =========================================================================

    public record SequenceModel(
            String name,
            String dataType,
            String startValue,
            String increment,
            String minValue,
            String maxValue,
            boolean isCycle,
            String comment) {}

    public record CustomTypeModel(
            String name, String category, List<String> enumValues, String baseType, String comment) {

        public CustomTypeModel {
            enumValues = CollectionUtils.unmodifiableCopy(enumValues);
        }
    }
}
