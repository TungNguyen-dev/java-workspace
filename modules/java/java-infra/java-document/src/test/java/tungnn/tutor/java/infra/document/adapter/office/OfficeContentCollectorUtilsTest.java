package tungnn.tutor.java.infra.document.adapter.office;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.xmlbeans.XmlObject;
import org.junit.jupiter.api.Test;

class OfficeContentCollectorUtilsTest {

    private static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    private static final String MC = "http://schemas.openxmlformats.org/markup-compatibility/2006";

    private static XWPFDocument documentWithBodyXml(String bodyXml) throws Exception {
        var document = new XWPFDocument();
        var xml = "<w:body xmlns:w=\"" + W + "\" xmlns:mc=\"" + MC + "\">" + bodyXml + "</w:body>";
        var parsed = XmlObject.Factory.parse(xml);
        try (var cursor = document.getDocument().getBody().newCursor()) {
            cursor.removeXmlContents();
            cursor.toFirstContentToken();
            try (var source = parsed.newCursor()) {
                source.toFirstChild();
                source.copyXmlContents(cursor);
            }
        }
        return new XWPFDocument(new java.io.ByteArrayInputStream(toBytes(document)));
    }

    private static byte[] toBytes(XWPFDocument document) throws Exception {
        var out = new java.io.ByteArrayOutputStream();
        document.write(out);
        return out.toByteArray();
    }

    private static List<String> texts(List<XWPFParagraph> paragraphs) {
        return paragraphs.stream().map(XWPFParagraph::getText).toList();
    }

    @Test
    void shouldCollectParagraphsInsideBlockContentControl() throws Exception {
        var document = documentWithBodyXml("<w:sdt><w:sdtContent><w:p><w:r><w:t>cover</w:t></w:r></w:p>"
                + "</w:sdtContent></w:sdt><w:p><w:r><w:t>body</w:t></w:r></w:p>");

        assertThat(texts(OfficeContentCollectorUtils.collectParagraphs(document)))
                .containsExactlyInAnyOrder("cover", "body");
    }

    @Test
    void shouldCollectParagraphsInsideTableOfTextBox() throws Exception {
        var document = documentWithBodyXml("<w:p><w:r><w:pict><v:shape xmlns:v=\"urn:schemas-microsoft-com:vml\">"
                + "<v:textbox><w:txbxContent>"
                + "<w:tbl><w:tr><w:tc><w:p><w:r><w:t>boxed</w:t></w:r></w:p></w:tc></w:tr></w:tbl>"
                + "</w:txbxContent></v:textbox></v:shape></w:pict></w:r></w:p>");

        assertThat(texts(OfficeContentCollectorUtils.collectParagraphs(document)))
                .contains("boxed");
    }

    private static final String ALTERNATE_CONTENT_TEXT_BOX = "<w:p><w:r><mc:AlternateContent>"
            + "<mc:Choice Requires=\"wps\"><w:drawing>"
            + "<wp:anchor xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\">"
            + "<a:graphic xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\"><a:graphicData uri=\"x\">"
            + "<wps:wsp xmlns:wps=\"http://schemas.microsoft.com/office/word/2010/wordprocessingShape\"><wps:txbx>"
            + "<w:txbxContent><w:p><w:r><w:t>Hel</w:t></w:r><w:r><w:t>lo</w:t></w:r></w:p>"
            + "<w:tbl><w:tr><w:tc><w:p><w:r><w:t>cell</w:t></w:r></w:p></w:tc></w:tr></w:tbl></w:txbxContent>"
            + "</wps:txbx></wps:wsp></a:graphicData></a:graphic></wp:anchor></w:drawing></mc:Choice>"
            + "<mc:Fallback><w:pict><v:shape xmlns:v=\"urn:schemas-microsoft-com:vml\"><v:textbox>"
            + "<w:txbxContent><w:p><w:r><w:t>Hello</w:t></w:r></w:p></w:txbxContent>"
            + "</v:textbox></v:shape></w:pict></mc:Fallback></mc:AlternateContent></w:r></w:p>";

    @Test
    void shouldCollectOnlyChoiceTextBoxFromAlternateContent() throws Exception {
        var document = documentWithBodyXml(ALTERNATE_CONTENT_TEXT_BOX);

        var paragraphs = OfficeContentCollectorUtils.collectTextBoxParagraphs(document);

        assertThat(paragraphs.stream().map(TextBoxParagraph::getText)).containsExactly("Hello", "cell");
        assertThat(paragraphs.stream().map(TextBoxParagraph::textBoxIndex).distinct())
                .hasSize(1);
    }

    @Test
    void shouldWriteTextBoxParagraphBackAndLeaveFallbackUntouched() throws Exception {
        var document = documentWithBodyXml(ALTERNATE_CONTENT_TEXT_BOX);

        var paragraph =
                OfficeContentCollectorUtils.collectTextBoxParagraphs(document).getFirst();
        paragraph.setText("Xin chào");

        assertThat(paragraph.getText()).isEqualTo("Xin chào");
        var xml = document.getDocument().xmlText();
        assertThat(xml.split("Xin chào", -1)).hasSize(2);
        assertThat(xml).contains(">Hello<");
    }

    private static final String DRAWING_PREFIX = "<w:drawing>"
            + "<wp:anchor xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\">"
            + "<a:graphic xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\"><a:graphicData uri=\"x\">"
            + "<wps:wsp xmlns:wps=\"http://schemas.microsoft.com/office/word/2010/wordprocessingShape\"><wps:txbx>";
    private static final String DRAWING_SUFFIX =
            "</wps:txbx></wps:wsp></a:graphicData></a:graphic></wp:anchor></w:drawing>";

    @Test
    void shouldCollectNestedTextBoxParagraphsExactlyOnce() throws Exception {
        var inner = "<w:r>" + DRAWING_PREFIX + "<w:txbxContent><w:p><w:r><w:t>inner</w:t></w:r></w:p></w:txbxContent>"
                + DRAWING_SUFFIX + "</w:r>";
        var document = documentWithBodyXml("<w:p><w:r><mc:AlternateContent><mc:Choice Requires=\"wps\">"
                + DRAWING_PREFIX
                + "<w:txbxContent><w:tbl><w:tr><w:tc><w:p><w:r><w:t>cell</w:t></w:r>" + inner
                + "</w:p></w:tc></w:tr></w:tbl>"
                + "</w:txbxContent>" + DRAWING_SUFFIX + "</mc:Choice></mc:AlternateContent></w:r></w:p>");

        var texts = OfficeContentCollectorUtils.collectTextBoxParagraphs(document).stream()
                .map(TextBoxParagraph::getText)
                .toList();

        assertThat(texts).containsExactlyInAnyOrder("cell", "inner");
    }

    @Test
    void shouldCollectTextBoxParagraphsOnceEach() throws Exception {
        var document = documentWithBodyXml("<w:p><w:r><w:pict><v:shape xmlns:v=\"urn:schemas-microsoft-com:vml\">"
                + "<v:textbox><w:txbxContent><w:p><w:r><w:t>plain</w:t></w:r></w:p></w:txbxContent></v:textbox>"
                + "</v:shape></w:pict></w:r></w:p>");

        assertThat(texts(OfficeContentCollectorUtils.collectParagraphs(document)).stream()
                        .filter("plain"::equals))
                .hasSize(1);
    }
}
