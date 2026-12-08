package tungnn.tutor.java.tool.doctrans.core.translator.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchOverride;
import tungnn.tutor.java.tool.doctrans.core.translator.text.BatchPolicy;

class TextTranslationBatchOverrideTest {

    private static final BatchPolicy DEFAULTS = new BatchPolicy(20, 3000);

    @Test
    void noneShouldKeepDefaults() {
        assertThat(BatchOverride.NONE.applyTo(DEFAULTS)).isEqualTo(DEFAULTS);
    }

    @Test
    void partialOverrideShouldReplaceOnlyGivenField() {
        var policy = new BatchOverride(5, null).applyTo(DEFAULTS);

        assertThat(policy.maxUnits()).isEqualTo(5);
        assertThat(policy.maxChars()).isEqualTo(3000);
    }

    @Test
    void invalidOverrideShouldBeRejected() {
        assertThatThrownBy(() -> new BatchOverride(0, null).applyTo(DEFAULTS))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
