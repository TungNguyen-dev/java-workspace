package tungnn.tutor.java.tool.doctrans.core.translator.document;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DocumentFormatTest {

    @Test
    void shouldResolveTheFormatAndContentTypeByExtension() {
        assertThat(DocumentFormat.fromFileName("Book.DOCX")).contains(DocumentFormat.DOCX);
        assertThat(DocumentFormat.fromFileName("a.markdown")).contains(DocumentFormat.MARKDOWN);
        assertThat(DocumentFormat.contentTypeOf("a.txt")).contains("text/plain; charset=UTF-8");
        assertThat(DocumentFormat.fromFileName("a.pdf")).isEmpty();
        assertThat(DocumentFormat.fromFileName("noextension")).isEmpty();
    }
}
