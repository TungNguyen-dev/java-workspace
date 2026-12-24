package tungnn.tutor.java.tool.citationcheck.reference;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.citationcheck.model.DocParagraph;

class ReferenceListUtilsTest {

    private static List<DocParagraph> paragraphs(String... texts) {
        var list = new java.util.ArrayList<DocParagraph>();
        var section = "";
        for (var text : texts) {
            if (text.startsWith("#")) {
                section = text.replaceFirst("^#+\\s*", "");
            }
            list.add(new DocParagraph(list.size(), section, text.replaceFirst("^#+\\s*", "")));
        }
        return list;
    }

    @Test
    void parsesNumberedVancouverEntries() {
        var parsed = ReferenceListUtils.parse(paragraphs(
                "# Body",
                "Text cites [1].",
                "# Tài liệu tham khảo",
                "1. Nguyen A, Tran B. Milk duct obstruction in lactation. J Obstet. 2020;5:1-3. doi:10.1000/abc123.",
                "[2] Lee K. Another study. https://example.org/study"));

        assertThat(parsed.entries()).hasSize(2);
        var first = parsed.entries().get(0);
        assertThat(first.key()).isEqualTo("1");
        assertThat(first.doi()).isEqualTo("10.1000/abc123");
        assertThat(first.year()).isEqualTo(2020);
        assertThat(first.title()).isEqualTo("Milk duct obstruction in lactation");
        assertThat(first.source()).isEqualTo("J Obstet");
        var second = parsed.entries().get(1);
        assertThat(second.key()).isEqualTo("2");
        assertThat(second.url()).isEqualTo("https://example.org/study");
        assertThat(parsed.numbered()).isTrue();
    }

    @Test
    void parsesAuthorYearEntries() {
        var parsed = ReferenceListUtils.parse(paragraphs(
                "# References", "Smith, J. A. (2019). Breast health in practice. Journal of Care, 4(2), 10-20."));

        var entry = parsed.entries().getFirst();
        assertThat(entry.key()).isEqualTo("Smith, 2019");
        assertThat(entry.authors()).isEqualTo("Smith, J. A");
        assertThat(entry.title()).isEqualTo("Breast health in practice");
        assertThat(entry.source()).isEqualTo("Journal of Care, 4(2), 10-20");
    }

    @Test
    void withoutHeadingThereAreNoReferences() {
        assertThat(ReferenceListUtils.parse(paragraphs("# Intro", "Nothing here"))
                        .entries())
                .isEmpty();
    }
}
