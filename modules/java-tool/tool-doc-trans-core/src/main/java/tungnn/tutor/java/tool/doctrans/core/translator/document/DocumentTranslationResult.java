package tungnn.tutor.java.tool.doctrans.core.translator.document;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;

public sealed interface DocumentTranslationResult
        permits DocumentTranslationResult.Success, DocumentTranslationResult.Failure {

    record TranslatedDocument(Path path) {}

    record Success(
            TranslatedDocument translatedDocument,
            TranslationStats stats,
            List<String> details,
            Map<String, String> artifacts,
            String usage)
            implements DocumentTranslationResult {

        public Success {
            stats = stats == null ? TranslationStats.NONE : stats;
            details = details == null ? List.of() : List.copyOf(details);
            artifacts = artifacts == null ? Map.of() : Map.copyOf(artifacts);
        }

        public Success(TranslatedDocument translatedDocument, TranslationStats stats) {
            this(translatedDocument, stats, List.of(), Map.of(), null);
        }
    }

    record Failure(TranslationError error, Exception cause) implements DocumentTranslationResult {

        public Failure(TranslationError error) {
            this(error, null);
        }
    }
}
