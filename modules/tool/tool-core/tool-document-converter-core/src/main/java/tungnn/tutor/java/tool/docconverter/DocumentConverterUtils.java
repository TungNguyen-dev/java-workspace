package tungnn.tutor.java.tool.docconverter;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import tungnn.tutor.java.infra.document.converter.DocxMarkdownConverterUtils;
import tungnn.tutor.java.infra.document.converter.MarkdownDocxConverterUtils;
import tungnn.tutor.java.infra.document.ingestion.TikaUtils;

public final class DocumentConverterUtils {

    private DocumentConverterUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String extractText(byte[] content) throws IOException {
        try (var in = new ByteArrayInputStream(content)) {
            return TikaUtils.extractContent(in);
        }
    }

    public static String docxToMarkdown(Path docx) throws IOException {
        return DocxMarkdownConverterUtils.toMarkdown(docx);
    }

    public static byte[] markdownToDocx(String markdown, DocxStyle style) throws IOException {
        var defaults = MarkdownDocxConverterUtils.Options.defaults();
        var options = new MarkdownDocxConverterUtils.Options(
                style.bodyFont(), defaults.codeFont(), style.bodySizePt(), defaults.lineSpacing(), defaults.headings());
        try (var document = MarkdownDocxConverterUtils.toDocument(markdown, options);
                var out = new ByteArrayOutputStream()) {
            document.write(out);
            return out.toByteArray();
        }
    }
}
