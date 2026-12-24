package tungnn.tutor.java.foundation.jdbc.extractor.strategy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class MetadataExtractStrategyHelpersTest {

    @Test
    void decodesPostgresTriggerBits() {
        int insert = 1 << 2;
        int delete = 1 << 3;
        int update = 1 << 4;
        int truncate = 1 << 5;
        int before = 1 << 1;
        int instead = 1 << 6;

        assertThat(PostgresMetadataExtractStrategy.triggerEvent(insert)).isEqualTo("INSERT");
        assertThat(PostgresMetadataExtractStrategy.triggerEvent(insert | delete))
                .isEqualTo("INSERT OR DELETE");
        assertThat(PostgresMetadataExtractStrategy.triggerEvent(insert | update | delete | truncate))
                .isEqualTo("INSERT OR UPDATE OR DELETE OR TRUNCATE");
        assertThat(PostgresMetadataExtractStrategy.triggerTiming(before)).isEqualTo("BEFORE");
        assertThat(PostgresMetadataExtractStrategy.triggerTiming(instead)).isEqualTo("INSTEAD OF");
        assertThat(PostgresMetadataExtractStrategy.triggerTiming(insert)).isEqualTo("AFTER");
    }

    @Test
    void mapsPostgresCascadeRulesAndCheckPredicates() {
        assertThat(PostgresMetadataExtractStrategy.cascadeRule("c")).isEqualTo("CASCADE");
        assertThat(PostgresMetadataExtractStrategy.cascadeRule("N")).isEqualTo("SET NULL");
        assertThat(PostgresMetadataExtractStrategy.cascadeRule("d")).isEqualTo("SET DEFAULT");
        assertThat(PostgresMetadataExtractStrategy.cascadeRule("r")).isEqualTo("RESTRICT");
        assertThat(PostgresMetadataExtractStrategy.cascadeRule("a")).isEqualTo("NO ACTION");
        assertThat(PostgresMetadataExtractStrategy.cascadeRule(null)).isEqualTo("NO ACTION");

        assertThat(PostgresMetadataExtractStrategy.checkPredicate("CHECK ((age > 0))"))
                .isEqualTo("((age > 0))");
        assertThat(PostgresMetadataExtractStrategy.checkPredicate(null)).isNull();
    }

    @Test
    void mapsOracleDeleteRules() {
        assertThat(OracleMetadataExtractStrategy.deleteRule("cascade")).isEqualTo("CASCADE");
        assertThat(OracleMetadataExtractStrategy.deleteRule("SET NULL")).isEqualTo("SET NULL");
        assertThat(OracleMetadataExtractStrategy.deleteRule("NO ACTION")).isEqualTo("NO ACTION");
        assertThat(OracleMetadataExtractStrategy.deleteRule(null)).isEqualTo("NO ACTION");
    }

    @Test
    void identifierFoldingDiffersPerEngine() {
        var postgres = new PostgresMetadataExtractStrategy();
        var oracle = new OracleMetadataExtractStrategy();
        var names = Arrays.asList(" users ", null, " ", "Orders");

        assertThat(postgres.normalizeWhitelist(names)).containsExactly("users", "Orders");
        assertThat(oracle.normalizeWhitelist(names)).containsExactly("USERS", "ORDERS");
        assertThat(oracle.normalizeIdentifier("hr")).isEqualTo("HR");
        assertThat(postgres.normalizeIdentifier("public")).isEqualTo("public");
    }

    @Test
    void recognisesEnginesByProductName() {
        assertThat(new PostgresMetadataExtractStrategy().supports("PostgreSQL")).isTrue();
        assertThat(new PostgresMetadataExtractStrategy().supports("Oracle")).isFalse();
        assertThat(new OracleMetadataExtractStrategy().supports("Oracle")).isTrue();
        assertThat(new OracleMetadataExtractStrategy().supports(null)).isFalse();
    }

    @Test
    void optionsCopyWhitelist() {
        var names = new java.util.ArrayList<>(List.of("a"));
        var options = MetadataExtractStrategy.ExtractionOptions.defaultOptions().withTableWhiteList(names);
        names.add("b");

        assertThat(options.tableWhiteList()).containsExactly("a");
        assertThat(MetadataExtractStrategy.ExtractionOptions.defaultOptions()
                        .withTableWhiteList(null)
                        .tableWhiteList())
                .isEmpty();
    }
}
