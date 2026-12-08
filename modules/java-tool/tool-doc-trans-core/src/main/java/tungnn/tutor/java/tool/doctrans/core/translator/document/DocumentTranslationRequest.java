package tungnn.tutor.java.tool.doctrans.core.translator.document;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;
import tungnn.tutor.java.tool.doctrans.core.TranslationOutputNameUtils;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

public sealed interface DocumentTranslationRequest
        permits DocumentTranslationRequest.Single, DocumentTranslationRequest.Batch {

    LanguageCode targetLanguage();

    TranslationOptions translationOptions();

    Glossary translationGlossary();

    record DocumentSource(Path path) {}

    record Single(
            DocumentSource documentSource,
            LanguageCode targetLanguage,
            TranslationOptions translationOptions,
            Glossary translationGlossary,
            Path outputPath)
            implements DocumentTranslationRequest {

        public Single {
            translationOptions = Objects.requireNonNullElse(translationOptions, TranslationOptions.NONE);
        }

        public Single(
                DocumentSource documentSource,
                LanguageCode targetLanguage,
                TranslationOptions translationOptions,
                Glossary translationGlossary) {
            this(documentSource, targetLanguage, translationOptions, translationGlossary, null);
        }

        public Path resolveOutputPath(Instant at) {
            if (outputPath != null) {
                return outputPath;
            }
            var documentPath = documentSource.path();
            var fileName = TranslationOutputNameUtils.translatedFileName(
                    documentPath.getFileName().toString(), targetLanguage, at);
            var parentDir = documentPath.getParent();
            return parentDir != null ? parentDir.resolve(fileName) : Path.of(fileName);
        }
    }

    record Batch(
            List<DocumentSource> documentSources,
            LanguageCode targetLanguage,
            TranslationOptions translationOptions,
            Glossary translationGlossary)
            implements DocumentTranslationRequest {

        public Batch {
            Objects.requireNonNull(documentSources, "documentSources must not be null");
            documentSources = List.copyOf(documentSources);
            translationOptions = Objects.requireNonNullElse(translationOptions, TranslationOptions.NONE);
        }

        public Single single(DocumentSource documentSource) {
            return new Single(documentSource, targetLanguage, translationOptions, translationGlossary);
        }
    }
}
