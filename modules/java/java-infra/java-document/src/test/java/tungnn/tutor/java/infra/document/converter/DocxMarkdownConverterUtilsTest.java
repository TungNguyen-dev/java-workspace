package tungnn.tutor.java.infra.document.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.poi.xwpf.usermodel.XWPFAbstractNum;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;

class DocxMarkdownConverterUtilsTest {

    @TempDir
    Path tempDir;

    private BigInteger addNumbering(XWPFDocument document, STNumberFormat.Enum format) {
        var numbering = document.createNumbering();
        var abstractNum = CTAbstractNum.Factory.newInstance();
        abstractNum.setAbstractNumId(BigInteger.ZERO);
        for (var level = 0; level < 3; level++) {
            var lvl = abstractNum.addNewLvl();
            lvl.setIlvl(BigInteger.valueOf(level));
            lvl.addNewNumFmt().setVal(format);
            lvl.addNewLvlText().setVal(format == STNumberFormat.BULLET ? "•" : "%" + (level + 1) + ".");
        }
        var abstractId = numbering.addAbstractNum(new XWPFAbstractNum(abstractNum));
        return numbering.addNum(abstractId);
    }

    private static XWPFParagraph item(XWPFDocument document, BigInteger numId, int level, String text) {
        var paragraph = document.createParagraph();
        paragraph.setNumID(numId);
        paragraph.setNumILvl(BigInteger.valueOf(level));
        if (!text.isEmpty()) {
            paragraph.createRun().setText(text);
        }
        return paragraph;
    }

    private String convert(XWPFDocument document) throws Exception {
        var path = tempDir.resolve("test.docx");
        try (var out = Files.newOutputStream(path)) {
            document.write(out);
        }
        return DocxMarkdownConverterUtils.toMarkdown(path);
    }

    @Test
    void shouldNestOrderedListItemsSoTheyParseBackAsNested() throws Exception {
        try (var document = new XWPFDocument()) {
            var numId = addNumbering(document, STNumberFormat.DECIMAL);
            item(document, numId, 0, "a");
            item(document, numId, 1, "b");

            var parsed = MarkdownDocumentUtils.parse(convert(document));

            assertThat(parsed.blocks()).hasSize(1);
            var list = (MarkdownBlock.OrderedList) parsed.blocks().getFirst();
            assertThat(list.items()).hasSize(1);
        }
    }

    @Test
    void shouldNotTreatNumIdZeroAsAList() throws Exception {
        try (var document = new XWPFDocument()) {
            item(document, BigInteger.ZERO, 0, "plain text");

            assertThat(convert(document)).isEqualTo("plain text\n");
        }
    }

    @Test
    void shouldSkipEmptyListItemsWithoutConsumingNumbers() throws Exception {
        try (var document = new XWPFDocument()) {
            var numId = addNumbering(document, STNumberFormat.DECIMAL);
            item(document, numId, 0, "");
            item(document, numId, 0, "second");

            assertThat(convert(document)).isEqualTo("1. second\n");
        }
    }

    @Test
    void shouldNotEmitEmptyBullets() throws Exception {
        try (var document = new XWPFDocument()) {
            var numId = addNumbering(document, STNumberFormat.BULLET);
            item(document, numId, 0, "");
            item(document, numId, 0, "x");

            assertThat(convert(document)).isEqualTo("- x\n");
        }
    }

    @Test
    void shouldEscapePipeInTableCells() throws Exception {
        try (var document = new XWPFDocument()) {
            var table = document.createTable(2, 2);
            table.getRow(0).getCell(0).setText("h1");
            table.getRow(0).getCell(1).setText("h2");
            table.getRow(1).getCell(0).setText("a|b");
            table.getRow(1).getCell(1).setText("c");

            assertThat(convert(document)).contains("| a\\|b | c |");
        }
    }

    @Test
    void shouldKeepTextOfBlockContentControls() throws Exception {
        try (var document = new XWPFDocument()) {
            var sdt = document.getDocument().getBody().addNewSdt();
            sdt.addNewSdtContent().addNewP().addNewR().addNewT().setStringValue("cover page");
            document.createParagraph().createRun().setText("body");

            assertThat(convert(document)).contains("cover page").contains("body");
        }
    }

    @Test
    void shouldKeepHeadingAndTableStructureInsideBlockContentControls() throws Exception {
        try (var document = new XWPFDocument()) {
            var content = document.getDocument().getBody().addNewSdt().addNewSdtContent();
            var heading = content.addNewP();
            heading.addNewPPr().addNewPStyle().setVal("Heading1");
            heading.addNewR().addNewT().setStringValue("Title");
            var table = content.addNewTbl();
            var header = table.addNewTr();
            header.addNewTc().addNewP().addNewR().addNewT().setStringValue("h1");
            header.addNewTc().addNewP().addNewR().addNewT().setStringValue("h2");
            var row = table.addNewTr();
            row.addNewTc().addNewP().addNewR().addNewT().setStringValue("a");
            row.addNewTc().addNewP().addNewR().addNewT().setStringValue("b");

            var markdown = convert(document);

            assertThat(markdown).contains("# Title").contains("| h1 | h2 |").contains("| a | b |");
        }
    }

    @Test
    void shouldKeepTextOfContentControlsInsideTableCells() throws Exception {
        try (var document = new XWPFDocument()) {
            var table = document.createTable(1, 2);
            table.getRow(0).getCell(0).setText("plain");
            table.getRow(0)
                    .getCell(1)
                    .getCTTc()
                    .addNewSdt()
                    .addNewSdtContent()
                    .addNewP()
                    .addNewR()
                    .addNewT()
                    .setStringValue("in control");

            assertThat(convert(document)).contains("in control");
        }
    }
}
