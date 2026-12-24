package tungnn.tutor.java.foundation.jdbc.extractor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.foundation.jdbc.extractor.model.DatabaseSchema;
import tungnn.tutor.java.foundation.jdbc.extractor.strategy.MetadataExtractStrategy;
import tungnn.tutor.java.foundation.jdbc.extractor.strategy.MetadataExtractStrategy.ExtractionOptions;

class DefaultMetadataExtractorTest {

    private static Connection connectionTo(String product) throws SQLException {
        var connection = mock(Connection.class);
        var metaData = mock(DatabaseMetaData.class);
        when(connection.getMetaData()).thenReturn(metaData);
        when(metaData.getDatabaseProductName()).thenReturn(product);
        return connection;
    }

    private static MetadataExtractStrategy strategySupporting(String product, DatabaseSchema schema) {
        var strategy = mock(MetadataExtractStrategy.class);
        when(strategy.supports(product)).thenReturn(true);
        when(strategy.extract(any(), any(), any(), any())).thenReturn(schema);
        return strategy;
    }

    @Test
    void customStrategiesOverrideBuiltInOnes() throws SQLException {
        var schema = mock(DatabaseSchema.class);
        var custom = strategySupporting("PostgreSQL", schema);
        var extractor = new DefaultMetadataExtractor(List.of(custom));

        assertThat(extractor.extract(connectionTo("PostgreSQL"), null, "public"))
                .isSameAs(schema);
    }

    @Test
    void builtInStrategiesRemainWhenCustomOnesAreGiven() throws SQLException {
        var custom = mock(MetadataExtractStrategy.class);
        var extractor = new DefaultMetadataExtractor(List.of(custom));

        assertThatThrownBy(() -> extractor.extract(connectionTo("MySQL"), null, "app"))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("MySQL");
    }

    @Test
    void passesGivenOptionsToTheStrategy() throws SQLException {
        var strategy = strategySupporting("X", mock(DatabaseSchema.class));
        var extractor = new DefaultMetadataExtractor(List.of(strategy));
        var options = ExtractionOptions.defaultOptions().withTableWhiteList(List.of("users"));

        extractor.extract(connectionTo("X"), null, "s", options);

        verify(strategy)
                .extract(
                        any(),
                        isNull(),
                        org.mockito.ArgumentMatchers.eq("s"),
                        org.mockito.ArgumentMatchers.eq(options));
    }

    @Test
    void metadataFailureIsWrapped() throws SQLException {
        var connection = mock(Connection.class);
        when(connection.getMetaData()).thenThrow(new SQLException("closed"));

        assertThatThrownBy(() -> new DefaultMetadataExtractor().extract(connection, null, "s"))
                .isInstanceOf(MetadataExtractionException.class)
                .hasMessageContaining("closed");
    }
}
