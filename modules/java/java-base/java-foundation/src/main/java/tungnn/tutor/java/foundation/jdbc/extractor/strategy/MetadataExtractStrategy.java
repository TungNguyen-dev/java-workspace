package tungnn.tutor.java.foundation.jdbc.extractor.strategy;

import java.sql.Connection;
import java.util.List;
import tungnn.tutor.java.foundation.collection.CollectionUtils;
import tungnn.tutor.java.foundation.jdbc.extractor.model.DatabaseSchema;

public interface MetadataExtractStrategy {

    DatabaseSchema extract(Connection connection, String catalog, String schema, ExtractionOptions options);

    boolean supports(String dbProductName);

    record ExtractionOptions(
            boolean includeTables,
            boolean includeViews,
            boolean includeProcedures,
            boolean includeTriggers,
            boolean includeSequences,
            boolean includeCustomTypes,
            List<String> tableWhiteList) {

        public ExtractionOptions {
            tableWhiteList = CollectionUtils.unmodifiableCopy(tableWhiteList);
        }

        public static ExtractionOptions defaultOptions() {
            return new ExtractionOptions(true, true, true, true, true, true, List.of());
        }

        public ExtractionOptions withTableWhiteList(List<String> tables) {
            return new ExtractionOptions(
                    includeTables,
                    includeViews,
                    includeProcedures,
                    includeTriggers,
                    includeSequences,
                    includeCustomTypes,
                    tables);
        }
    }
}
