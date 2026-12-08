package tungnn.tutor.java.tool.doctrans.core.translator.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

class TextTranslationRequestTest {

    @Test
    void singleShouldKeepSharedFieldsOfBatch() {
        var options = new TranslationOptions("tcm", List.of());
        var glossary = Glossary.EMPTY;
        var unit = new TextTranslationRequest.TextUnit("1", "a");
        var batch = new TextTranslationRequest.Batch(List.of(unit), LanguageCode.VI, options, glossary);

        var single = batch.single(unit);

        assertThat(single.textUnit()).isEqualTo(unit);
        assertThat(single.targetLanguage()).isEqualTo(LanguageCode.VI);
        assertThat(single.translationOptions()).isSameAs(options);
        assertThat(single.translationGlossary()).isSameAs(glossary);
    }

    @Test
    void batchShouldCopyTextUnitsDefensively() {
        var units = new ArrayList<TextTranslationRequest.TextUnit>();
        units.add(new TextTranslationRequest.TextUnit("1", "a"));
        var batch = new TextTranslationRequest.Batch(units, LanguageCode.VI, null, null);

        units.add(new TextTranslationRequest.TextUnit("2", "b"));

        assertThat(batch.textUnits()).hasSize(1);
    }

    @Test
    void batchShouldRejectNullTextUnits() {
        assertThatThrownBy(() -> new TextTranslationRequest.Batch(null, LanguageCode.VI, null, null))
                .isInstanceOf(NullPointerException.class);
    }
}
