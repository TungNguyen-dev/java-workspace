package tungnn.tutor.java.tool.doctrans.core.translator.text;

import java.util.List;
import java.util.Objects;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationContext;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

public sealed interface TextTranslationRequest permits TextTranslationRequest.Single, TextTranslationRequest.Batch {

    LanguageCode targetLanguage();

    TranslationContext translationContext();

    Glossary translationGlossary();

    record TextUnit(String id, String content) {}

    record Single(
            TextUnit textUnit,
            LanguageCode targetLanguage,
            TranslationContext translationContext,
            Glossary translationGlossary)
            implements TextTranslationRequest {}

    record Batch(
            List<TextUnit> textUnits,
            LanguageCode targetLanguage,
            TranslationContext translationContext,
            Glossary translationGlossary)
            implements TextTranslationRequest {

        public Batch {
            Objects.requireNonNull(textUnits, "textUnits must not be null");
            textUnits = List.copyOf(textUnits);
        }

        public Single single(TextUnit textUnit) {
            return new Single(textUnit, targetLanguage, translationContext, translationGlossary);
        }
    }
}
