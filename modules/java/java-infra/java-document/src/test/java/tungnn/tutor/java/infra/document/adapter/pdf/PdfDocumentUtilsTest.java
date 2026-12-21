package tungnn.tutor.java.infra.document.adapter.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.infra.document.adapter.pdf.stripper.PositionAwareStripper;
import tungnn.tutor.java.infra.document.adapter.pdf.stripper.WordAwareStripper;

class PdfDocumentUtilsTest {

    @TempDir
    Path tempDir;

    private static byte[] pdfWithPages(String... pageTexts) throws Exception {
        try (var document = new PDDocument();
                var out = new ByteArrayOutputStream()) {
            var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (var text : pageTexts) {
                var page = new PDPage();
                document.addPage(page);
                try (var stream = new PDPageContentStream(document, page)) {
                    stream.beginText();
                    stream.setFont(font, 12);
                    stream.newLineAtOffset(50, 700);
                    stream.showText(text);
                    stream.endText();
                }
            }
            document.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void shouldExtractWordChunksFromEveryPage() throws Exception {
        try (var document = PdfDocumentUtils.readDocument(new ByteArrayInputStream(pdfWithPages("alpha", "beta")))) {
            var chunks = PdfDocumentUtils.extractWordChunk(document, new WordAwareStripper());

            assertThat(chunks.stream().map(WordAwareStripper.WordChunk::pageNo).distinct())
                    .containsExactly(1, 2);
            assertThat(chunks.stream().map(WordAwareStripper.WordChunk::text))
                    .anyMatch(text -> text.contains("alpha"))
                    .anyMatch(text -> text.contains("beta"));
        }
    }

    @Test
    void shouldExtractTextChunksFromEveryPage() throws Exception {
        try (var document = PdfDocumentUtils.readDocument(new ByteArrayInputStream(pdfWithPages("alpha", "beta")))) {
            var chunks = PdfDocumentUtils.extractTextChunk(document, new PositionAwareStripper());

            var text = chunks.stream()
                    .map(PositionAwareStripper.TextChunk::text)
                    .collect(java.util.stream.Collectors.joining());
            assertThat(text).contains("alpha").contains("beta");
        }
    }

    @Test
    void shouldWriteChunksBackToAPdf() throws Exception {
        try (var document = PdfDocumentUtils.readDocument(new ByteArrayInputStream(pdfWithPages("alpha")))) {
            var chunks = PdfDocumentUtils.extractWordChunk(document, new WordAwareStripper());
            var target = tempDir.resolve("out.pdf");

            PdfDocumentUtils.writeDocument(target, chunks);

            assertThat(Files.size(target)).isPositive();
        }
    }
}
