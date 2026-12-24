package tungnn.tutor.java.tool.citationcheck.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

class CitationDocumentUtilsTest {

    @Test
    void readsMarkdownParagraphsAndSections() throws IOException {
        var text = "# Intro\n\nFirst line\nsecond line [1].\n\n## Tài liệu tham khảo\n\n1. Smith J. Title. J. 2020.\n";

        var paragraphs = CitationDocumentUtils.read("a.md", text.getBytes(StandardCharsets.UTF_8));

        assertThat(paragraphs)
                .extracting("text")
                .containsExactly(
                        "Intro", "First line second line [1].", "Tài liệu tham khảo", "1. Smith J. Title. J. 2020.");
        assertThat(paragraphs.get(1).section()).isEqualTo("Intro");
        assertThat(paragraphs.get(3).section()).isEqualTo("Tài liệu tham khảo");
    }

    @Test
    void consecutiveListLinesAreSeparateParagraphs() throws IOException {
        var text = "# References\n1. First entry\ncontinues here\n2. Second entry\n[3] Third entry\n";

        var paragraphs = CitationDocumentUtils.read("a.md", text.getBytes(StandardCharsets.UTF_8));

        assertThat(paragraphs)
                .extracting("text")
                .containsExactly("References", "1. First entry continues here", "2. Second entry", "[3] Third entry");
    }

    @Test
    void readsDocxHeadingsAndParagraphs() throws IOException {
        byte[] bytes;
        try (var document = new XWPFDocument();
                var out = new ByteArrayOutputStream()) {
            document.createParagraph().setStyle("Heading1");
            document.getParagraphs().getFirst().createRun().setText("Body");
            document.createParagraph().createRun().setText("Cited [1].");
            document.write(out);
            bytes = out.toByteArray();
        }

        var paragraphs = CitationDocumentUtils.read("a.docx", bytes);

        assertThat(paragraphs).extracting("text").containsExactly("Body", "Cited [1].");
        assertThat(paragraphs.get(1).section()).isEqualTo("Body");
    }

    @Test
    void rejectsUnsupportedFiles() {
        assertThatThrownBy(() -> CitationDocumentUtils.read("a.pdf", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
