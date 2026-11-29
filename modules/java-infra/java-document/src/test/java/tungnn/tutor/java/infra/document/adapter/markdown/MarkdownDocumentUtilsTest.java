package tungnn.tutor.java.infra.document.adapter.markdown;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;

class MarkdownDocumentUtilsTest {

    private static String roundTrip(String markdown) {
        return MarkdownDocumentUtils.parse(markdown).toMarkdown();
    }

    @Test
    void shouldParseFencedCodeWithoutTrailingNewline() {
        var document = MarkdownDocumentUtils.parse("```java\ncode\n```\n");

        assertThat(document.blocks()).containsExactly(new MarkdownBlock.CodeBlock("java", "code"));
    }

    @Test
    void shouldKeepFencedCodeStableAcrossRoundTrips() {
        var once = roundTrip("```java\ncode\nmore\n```\n");

        assertThat(once).isEqualTo("```java\ncode\nmore\n```");
        assertThat(roundTrip(once)).isEqualTo(once);
        assertThat(roundTrip(roundTrip(once))).isEqualTo(once);
    }

    @Test
    void shouldKeepIndentedCodeStableAcrossRoundTrips() {
        var once = roundTrip("text\n\n    indented\n    lines\n");

        assertThat(roundTrip(once)).isEqualTo(once);
        assertThat(roundTrip(roundTrip(once))).isEqualTo(once);
    }

    @Test
    void shouldPreserveIntentionalBlankLineAtEndOfCode() {
        var document = MarkdownDocumentUtils.parse("```\ncode\n\n```\n");

        assertThat(document.blocks()).containsExactly(new MarkdownBlock.CodeBlock("", "code\n"));
    }
}
