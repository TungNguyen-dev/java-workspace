package tungnn.tutor.java.tool.dbschema;

import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import tungnn.tutor.java.foundation.jdbc.ConnectionArgsUtils;
import tungnn.tutor.java.foundation.jdbc.ConnectionConfig;
import tungnn.tutor.java.foundation.jdbc.ConnectionUtils;
import tungnn.tutor.java.foundation.jdbc.JdbcException;
import tungnn.tutor.java.tool.dbschema.model.DatabaseSchema;

public final class DbSchemaApp {

    private static final String USAGE = "Usage: " + ConnectionArgsUtils.USAGE + " [--schema <name>]";

    private DbSchemaApp() {}

    public static void main(String[] args) {
        var code = run(args, ConnectionUtils::open, ConnectionArgsUtils::readPassword, System.out, System.err);
        if (code != 0) {
            System.exit(code);
        }
    }

    static int run(
            String[] args,
            Function<ConnectionConfig, Connection> opener,
            Function<String, char[]> passwordPrompt,
            PrintStream out,
            PrintStream err) {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            out.println(USAGE);
            return 0;
        }

        ConnectionConfig config;
        try {
            config = ConnectionArgsUtils.parse(args, passwordPrompt);
        } catch (IllegalArgumentException | IllegalStateException e) {
            err.println(e.getMessage());
            err.println(USAGE);
            return 2;
        }

        out.println("Connecting to Database...");

        try (Connection connection = opener.apply(config)) {
            out.println("Connected successfully!");

            MetadataExtractor extractor = new DefaultMetadataExtractor();

            // -----------------------------------------------------------------
            // DEMO 1: Extract the whole schema (default)
            // -----------------------------------------------------------------
            out.println("\n>>> Running Full Metadata Extraction...");
            long startTime = System.currentTimeMillis();
            DatabaseSchema dbSchema = extractor.extract(connection, null, config.schema());
            long duration = System.currentTimeMillis() - startTime;

            out.printf("Extractor completed in %d ms%n%n", duration);

            // Print the extracted information
            printSchemaOverview(dbSchema, out);
            printDetailedSchema(dbSchema, out);
            return 0;
        } catch (JdbcException | SQLException | MetadataExtractionException e) {
            err.println("Database Connection / Extraction Error: " + e.getMessage());
            return 1;
        }
    }

    // =========================================================================
    // PRINT HELPERS
    // =========================================================================

    private static void printSchemaOverview(DatabaseSchema schema, PrintStream out) {
        if (schema == null) {
            out.println("Schema is null!");
            return;
        }

        out.println("==================================================");
        out.println("               SCHEMA OVERVIEW                    ");
        out.println("==================================================");
        if (schema.meta() != null) {
            out.printf("Database Name  : %s%n", schema.meta().databaseName());
            out.printf("Schema Name    : %s%n", schema.meta().schemaName());
            out.printf(
                    "Engine         : %s (v%s)%n",
                    schema.meta().engineName(), schema.meta().engineVersion());
            out.printf("Extracted At   : %s%n", schema.meta().extractedAt());
        }
        out.println("--------------------------------------------------");
        out.printf(
                "Tables Count    : %d%n",
                schema.tables() != null ? schema.tables().size() : 0);
        out.printf(
                "Views Count     : %d%n",
                schema.views() != null ? schema.views().size() : 0);
        out.printf(
                "Procedures Count: %d%n",
                schema.procedures() != null ? schema.procedures().size() : 0);
        out.printf(
                "Functions Count : %d%n",
                schema.functions() != null ? schema.functions().size() : 0);
        out.printf(
                "Triggers Count  : %d%n",
                schema.triggers() != null ? schema.triggers().size() : 0);
        out.printf(
                "Sequences Count : %d%n",
                schema.sequences() != null ? schema.sequences().size() : 0);
        out.printf(
                "Custom Types    : %d%n",
                schema.customTypes() != null ? schema.customTypes().size() : 0);
        out.println("==================================================\n");
    }

    private static void printDetailedSchema(DatabaseSchema schema, PrintStream out) {
        if (schema == null) return;

        // 1. Tables & Columns
        if (schema.tables() != null && !schema.tables().isEmpty()) {
            out.println("### 1. TABLES & COLUMNS");
            schema.tables().forEach((tableName, table) -> {
                out.printf(
                        "%n[Table]: %s (Engine: %s, Comment: %s)%n",
                        tableName, table.engine() != null ? table.engine() : "", formatComment(table.comment()));

                // Collect all items of the table into a list to identify the exact last element
                List<String> items = new ArrayList<>();

                // 1.1 Columns (printed first)
                if (table.columns() != null) {
                    table.columns().forEach((colName, col) -> {
                        items.add(String.format(
                                "Column: %-20s | Raw Type: %-15s | Nullable: %-5b | Default: %-10s | Comment: %s",
                                col.name(),
                                col.rawType(),
                                col.isNullable(),
                                col.defaultValue(),
                                formatComment(col.comment())));
                    });
                }

                // 1.2 Primary Key
                if (table.primaryKey() != null) {
                    items.add(String.format(
                            "PK: %s %s",
                            table.primaryKey().name(), table.primaryKey().columns()));
                }

                // 1.3 Foreign Keys
                if (table.foreignKeys() != null && !table.foreignKeys().isEmpty()) {
                    table.foreignKeys().forEach((fkName, fk) -> {
                        items.add(String.format(
                                "FK: %s %s -> %s%s [onDelete: %s]",
                                fkName, fk.columns(), fk.referencedTable(), fk.referencedColumns(), fk.onDelete()));
                    });
                }

                // 1.4 Check Constraints
                if (table.checkConstraints() != null
                        && !table.checkConstraints().isEmpty()) {
                    table.checkConstraints().forEach((chkName, chk) -> {
                        items.add(String.format("CHECK: %s (%s)", chkName, chk.predicateExpression()));
                    });
                }

                // Print the items to the console with branch prefixes (├─ or └─)
                for (int i = 0; i < items.size(); i++) {
                    boolean isLast = (i == items.size() - 1);
                    String prefix = isLast ? "  └─ " : "  ├─ ";
                    out.println(prefix + items.get(i));
                }
            });
            out.println();
        }

        // 2. Views
        if (schema.views() != null && !schema.views().isEmpty()) {
            out.println("### 2. VIEWS");
            schema.views().forEach((viewName, view) -> {
                out.printf("- [View]: %s (Comment: %s)%n", viewName, formatComment(view.comment()));
            });
            out.println();
        }

        // 3. Routines (Functions & Procedures)
        if (schema.functions() != null && !schema.functions().isEmpty()) {
            out.println("### 3. FUNCTIONS");
            schema.functions().forEach((funcName, func) -> {
                out.printf("- [Function]: %s | ReturnType: %s%n", funcName, func.rawReturnType());
            });
            out.println();
        }

        // 4. Triggers
        if (schema.triggers() != null && !schema.triggers().isEmpty()) {
            out.println("### 4. TRIGGERS");
            schema.triggers().forEach((trigName, trig) -> {
                out.printf(
                        "- [Trigger]: %s | Target: %s | Timing: %s | Event: %s%n",
                        trigName, trig.targetTable(), trig.timing(), trig.event());
            });
            out.println();
        }

        // 5. Sequences
        if (schema.sequences() != null && !schema.sequences().isEmpty()) {
            out.println("### 5. SEQUENCES");
            schema.sequences().forEach((seqName, seq) -> {
                out.printf(
                        "- [Sequence]: %s | Start: %s | Increment: %s%n", seqName, seq.startValue(), seq.increment());
            });
            out.println();
        }

        // 6. Custom Types (ENUMs, Composite, etc.)
        if (schema.customTypes() != null && !schema.customTypes().isEmpty()) {
            out.println("### 6. CUSTOM TYPES");
            schema.customTypes().forEach((typeName, type) -> {
                out.printf("- [Type]: %s | Category: %s | Values: %s%n", typeName, type.category(), type.enumValues());
            });
            out.println();
        }
    }

    private static String formatComment(String comment) {
        if (comment == null) {
            return "";
        }
        return comment.replaceAll("\\r?\\n|\\r", " ");
    }
}
