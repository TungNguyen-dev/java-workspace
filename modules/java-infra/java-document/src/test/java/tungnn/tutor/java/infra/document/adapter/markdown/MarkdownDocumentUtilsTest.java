package tungnn.tutor.java.infra.document.adapter.markdown;

import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement;
import java.util.ArrayList;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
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

    @Test
    void readWithoutListsShouldKeepNumberedParagraphs(@TempDir Path dir)
            throws IOException {
        var document = MarkdownDocumentUtils.parse("# title\n\nbody");
        var blocks = new ArrayList<>(document.blocks());
        blocks.add(new MarkdownBlock.Paragraph("1. first"));
        blocks.add(new MarkdownBlock.Paragraph("1. second"));
        blocks.add(new MarkdownBlock.CodeBlock("", "code"));
        var written = new MarkdownElement.MarkdownDocument(blocks);
        var file = dir.resolve("book.md");

        MarkdownDocumentUtils.writeDocument(written, file);

        assertThat(MarkdownDocumentUtils.readDocumentWithoutLists(file))
                .isEqualTo(written);
    }
}
