package tungnn.tutor.java.tool.doctrans.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class TranslationOutputNameUtilsTest {

    @Test
    void shouldAppendTheCountryCodeAndTheEpochSecond() {
        assertThat(TranslationOutputNameUtils.translatedFileName(
                        "my.book.docx", LanguageCode.VI, Instant.ofEpochSecond(42)))
                .isEqualTo("my.book_VN_42.docx");
    }
}
