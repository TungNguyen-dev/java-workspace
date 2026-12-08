package tungnn.tutor.java.tool.doctrans.core.document;

import java.nio.file.Path;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;

public sealed interface DocumentTranslationResult
        permits DocumentTranslationResult.Success, DocumentTranslationResult.Failure {

    record TranslatedDocument(Path path) {}

    record Success(TranslatedDocument translatedDocument, TranslationStats stats)
            implements DocumentTranslationResult {}

    record Failure(TranslationError error) implements DocumentTranslationResult {}
}
