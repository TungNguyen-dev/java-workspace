package tungnn.tutor.java.foundation.jdbc.extractor.strategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tungnn.tutor.java.foundation.jdbc.extractor.DefaultMetadataExtractor;
import tungnn.tutor.java.foundation.jdbc.extractor.MetadataExtractionException;
import tungnn.tutor.java.foundation.jdbc.extractor.model.DatabaseSchema;
import tungnn.tutor.java.foundation.jdbc.extractor.strategy.MetadataExtractStrategy.ExtractionOptions;
import tungnn.tutor.java.testing.FixtureUtils;

@EnabledIfEnvironmentVariable(named = "DB_LIVE_TEST", matches = "true")
class PostgresMetadataExtractStrategyLiveIT {

    private static PostgreSQLContainer postgres;
    private static Connection connection;
    private static DatabaseSchema schema;

    @BeforeAll
    static void startDatabase() throws Exception {
        // Data lives in memory: faster, and nothing is written to the Docker VM disk
        postgres = new PostgreSQLContainer("postgres:17").withTmpFs(Map.of("/var/lib/postgresql/data", "rw"));
        postgres.start();
        connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        try (var statement = connection.createStatement()) {
            statement.execute(FixtureUtils.read("postgres-schema.sql"));
        }
        schema = new DefaultMetadataExtractor().extract(connection, null, "app");
    }

    @AfterAll
    static void stopDatabase() throws Exception {
        if (connection != null) connection.close();
        if (postgres != null) postgres.stop();
    }

    @Test
    void extractsTablesWithCommentsAndConstraints() {
        assertThat(schema.tables()).containsOnlyKeys("customers", "orders");

        var customers = schema.tables().get("customers");
        assertThat(customers.comment()).isEqualTo("People who buy");
        assertThat(customers.columns().get("email").comment()).isEqualTo("Login e-mail");
        assertThat(customers.columns().get("id").isAutoIncrement()).isTrue();
        assertThat(customers.primaryKey().columns()).containsExactly("id");
        assertThat(customers.uniqueKeys().get("customers_email_key").columns()).containsExactly("email");
        assertThat(customers.checkConstraints().get("age_positive").predicateExpression())
                .contains("age > 0");

        var fk = schema.tables().get("orders").foreignKeys().values().iterator().next();
        assertThat(fk.referencedTable()).isEqualTo("customers");
        assertThat(fk.columns()).containsExactly("customer_id");
        assertThat(fk.onDelete()).isEqualTo("CASCADE");
        assertThat(fk.onUpdate()).isEqualTo("NO ACTION");
    }

    @Test
    void readsIndexColumnsForIncludePartialAndExpressionIndexes() {
        var indexes = schema.tables().get("orders").indexes();

        assertThat(indexes.get("orders_cover_idx").columns())
                .extracting(DatabaseSchema.IndexModel.IndexColumn::name)
                .containsExactly("customer_id");
        assertThat(indexes.get("orders_partial_idx").columns())
                .extracting(DatabaseSchema.IndexModel.IndexColumn::name, DatabaseSchema.IndexModel.IndexColumn::order)
                .containsExactly(org.assertj.core.api.Assertions.tuple("customer_id", "DESC"));
        assertThat(indexes.get("orders_expr_idx").columns().getFirst().name()).contains("lower(note)");
        assertThat(indexes).doesNotContainKey("orders_pkey");
    }

    @Test
    void keepsOverloadedFunctionsApart() {
        var adds = schema.functions().values().stream()
                .filter(f -> f.name().equals("add"))
                .toList();

        assertThat(adds).hasSize(2);
        assertThat(adds)
                .allSatisfy(f -> assertThat(f.parameters())
                        .extracting(DatabaseSchema.RoutineModel.ParameterModel::name)
                        .containsExactly("a", "b"));
        assertThat(adds)
                .filteredOn(DatabaseSchema.RoutineModel::isDeterministic)
                .hasSize(1);
        assertThat(schema.procedures().values())
                .extracting(DatabaseSchema.RoutineModel::name)
                .containsExactly("noop");
    }

    @Test
    void extractsViewCommentsTriggersSequencesAndEnums() {
        assertThat(schema.views().get("open_orders").comment()).isEqualTo("Orders not finished");

        var trigger = schema.triggers().get("orders.orders_audit");
        assertThat(trigger.event()).isEqualTo("INSERT OR DELETE");
        assertThat(trigger.timing()).isEqualTo("AFTER");
        assertThat(trigger.comment()).isEqualTo("Audit trail");

        assertThat(schema.sequences().get("order_seq").increment()).isEqualTo("5");
        assertThat(schema.sequences().get("order_seq").startValue()).isEqualTo("100");

        assertThat(schema.customTypes().get("status").enumValues()).containsExactly("NEW", "DONE");
    }

    @Test
    void keepsArrayElementTypes() {
        var tags = schema.tables().get("customers").columns().get("tags");
        assertThat(tags.dataType()).isEqualTo("TEXT[]");
        assertThat(tags.rawType()).isEqualTo("text[]");

        var keys = functionNamed("pairs").parameters().getFirst();
        assertThat(keys.dataType()).isEqualTo("TEXT[]");
    }

    @Test
    void keepsColumnNamesInTableReturnTypes() {
        assertThat(functionNamed("pairs").returnType()).isEqualTo("TABLE(k text, \"Value\" integer)");
    }

    @Test
    void skipsExtensionRoutinesAndIncludesMaterializedViews() {
        assertThat(schema.functions().values())
                .extracting(DatabaseSchema.RoutineModel::name)
                .containsExactlyInAnyOrder("add", "add", "pairs", "touch");
        assertThat(schema.views()).containsOnlyKeys("open_orders", "order_totals");
    }

    @Test
    void rejectsASchemaThatDoesNotExist() {
        for (var name : List.of("missing", "App")) {
            assertThatThrownBy(() -> new DefaultMetadataExtractor().extract(connection, null, name))
                    .isInstanceOf(MetadataExtractionException.class)
                    .hasMessageContaining(name);
        }
    }

    private static DatabaseSchema.RoutineModel functionNamed(String name) {
        return schema.functions().values().stream()
                .filter(f -> f.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void whitelistMatchesLowerCaseNamesAndOptionsSkipSections() {
        var options = new ExtractionOptions(true, false, false, false, false, false, List.of("orders"));

        var filtered = new DefaultMetadataExtractor().extract(connection, null, "app", options);

        assertThat(filtered.tables()).containsOnlyKeys("orders");
        assertThat(filtered.views()).isEmpty();
        assertThat(filtered.functions()).isEmpty();
        assertThat(filtered.sequences()).isEmpty();
    }
}
