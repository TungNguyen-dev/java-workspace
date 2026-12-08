package tungnn.tutor.java.tool.doctrans.core.translator.text;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

public sealed interface TextTranslationRequest permits TextTranslationRequest.Single, TextTranslationRequest.Batch {

    LanguageCode targetLanguage();

    TranslationOptions translationOptions();

    Glossary translationGlossary();

    record TextUnit(String id, String content) {}

    // the options feed the system prompt, so they stay out of the JSON sent as data
    record Single(
            TextUnit textUnit,
            LanguageCode targetLanguage,
            @JsonIgnore TranslationOptions translationOptions,
            Glossary translationGlossary)
            implements TextTranslationRequest {

        public Single {
            translationOptions = Objects.requireNonNullElse(translationOptions, TranslationOptions.NONE);
        }
    }

    record Batch(
            List<TextUnit> textUnits,
            LanguageCode targetLanguage,
            @JsonIgnore TranslationOptions translationOptions,
            Glossary translationGlossary)
            implements TextTranslationRequest {

        public Batch {
            Objects.requireNonNull(textUnits, "textUnits must not be null");
            textUnits = List.copyOf(textUnits);
            translationOptions = Objects.requireNonNullElse(translationOptions, TranslationOptions.NONE);
        }

        public Single single(TextUnit textUnit) {
            return new Single(textUnit, targetLanguage, translationOptions, translationGlossary);
        }
    }
}
