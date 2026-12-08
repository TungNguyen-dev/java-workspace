package tungnn.tutor.java.tool.citationcheck.reference;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.citationcheck.model.DocParagraph;
import tungnn.tutor.java.tool.citationcheck.model.ParsedReferences;

class InTextCitationUtilsTest {

    @Test
    void expandsNumericListsAndRanges() {
        var paragraphs = List.of(new DocParagraph(0, "Body", "Milk stasis is common [1, 4] and treated early [2–3]."));

        var found = InTextCitationUtils.extract(paragraphs, ParsedReferences.NONE);

        assertThat(found).hasSize(2);
        assertThat(found.get(0).keys()).containsExactly("1", "4");
        assertThat(found.get(1).keys()).containsExactly("2", "3");
        assertThat(found.get(1).context()).startsWith("Milk stasis");
    }

    @Test
    void readsAuthorYearGroups() {
        var paragraphs = List.of(
                new DocParagraph(0, "Body", "This is known (Smith et al., 2019; Nguyễn 2020a) but not (năm 2021)."));

        var found = InTextCitationUtils.extract(paragraphs, ParsedReferences.NONE);

        assertThat(found).hasSize(1);
        assertThat(found.getFirst().keys()).containsExactly("Smith, 2019", "Nguyễn, 2020");
    }

    @Test
    void skipsTheReferenceListItself() {
        var paragraphs = List.of(
                new DocParagraph(0, "Body", "Cited [1]."),
                new DocParagraph(1, "References", "References"),
                new DocParagraph(2, "References", "[1] Smith J. Title. J. 2019."));
        var references = new ParsedReferences(1, "References", List.of());

        assertThat(InTextCitationUtils.extract(paragraphs, references)).hasSize(1);
    }
}
