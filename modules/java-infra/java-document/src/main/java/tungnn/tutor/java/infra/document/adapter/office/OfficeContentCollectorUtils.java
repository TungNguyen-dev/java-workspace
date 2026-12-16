package tungnn.tutor.java.infra.document.adapter.office;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.xml.namespace.QName;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xslf.usermodel.*;
import org.apache.poi.xssf.usermodel.*;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTP;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSdtBlock;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTbl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTxbxContent;

public final class OfficeContentCollectorUtils {
    private static final QName PARAGRAPH = new QName(TextBoxParagraph.WORD_NAMESPACE, "p");
    private static final QName TABLE = new QName(TextBoxParagraph.WORD_NAMESPACE, "tbl");
    private static final QName ALTERNATE_CONTENT_FALLBACK =
            new QName("http://schemas.openxmlformats.org/markup-compatibility/2006", "Fallback");

    private OfficeContentCollectorUtils() {}

    public static List<XWPFParagraph> collectParagraphs(XWPFDocument document) {
        var paragraphs = new ArrayList<XWPFParagraph>();
        for (var header : document.getHeaderList()) {
            collectParagraphs(header, paragraphs);
        }
        collectParagraphs(document, paragraphs);
        for (var footer : document.getFooterList()) {
            collectParagraphs(footer, paragraphs);
        }
        forEachTextBox(document, (owner, txbx) -> {
            txbx.getPList().forEach(ctp -> paragraphs.add(new XWPFParagraph(ctp, owner)));
            txbx.getTblList().forEach(tbl -> collectParagraphs(new XWPFTable(tbl, owner), paragraphs));
        });
        return paragraphs;
    }

    public static List<XWPFTableCell> collectTableCells(XWPFDocument document) {
        var cells = new ArrayList<XWPFTableCell>();
        for (var header : document.getHeaderList()) {
            collectTableCells(header, cells);
        }
        collectTableCells(document, cells);
        for (var footer : document.getFooterList()) {
            collectTableCells(footer, cells);
        }
        forEachTextBox(
                document,
                (owner, txbx) -> txbx.getTblList().forEach(tbl -> collectTableCells(new XWPFTable(tbl, owner), cells)));
        return cells;
    }

    public static List<TextBoxParagraph> collectTextBoxParagraphs(XWPFDocument document) {
        // XMLBeans leaves everything under mc:AlternateContent (and DrawingML text boxes) untyped, so those text boxes
        // cannot be wrapped as XWPFParagraph. Word stores the same box twice (mc:Choice and mc:Fallback); only
        // mc:Choice is read, which is what Word 2010+ displays.
        var paragraphs = new ArrayList<TextBoxParagraph>();
        var roots = new ArrayList<XmlObject>();
        roots.add(document.getDocument());
        document.getHeaderList().forEach(header -> roots.add(header._getHdrFtr()));
        document.getFooterList().forEach(footer -> roots.add(footer._getHdrFtr()));
        var textBoxIndex = 0;
        for (var root : roots) {
            for (var textBox : untypedTextBoxes(root)) {
                collectTextBoxParagraphs(textBox, textBoxIndex++, paragraphs);
            }
        }
        return paragraphs;
    }

    private static List<XmlObject> untypedTextBoxes(XmlObject root) {
        var textBoxes = new ArrayList<XmlObject>();
        try (XmlCursor cursor = root.newCursor()) {
            while (cursor.hasNextToken()) {
                if (cursor.isStart()
                        && TextBoxParagraph.TEXT_BOX_CONTENT.equals(cursor.getName())
                        && !(cursor.getObject() instanceof CTTxbxContent)
                        && !isInAlternateContentFallback(cursor)) {
                    textBoxes.add(cursor.getObject());
                }
                cursor.toNextToken();
            }
        }
        return textBoxes;
    }

    private static boolean isInAlternateContentFallback(XmlCursor cursor) {
        try (XmlCursor ancestor = cursor.newCursor()) {
            while (ancestor.toParent()) {
                if (ALTERNATE_CONTENT_FALLBACK.equals(ancestor.getName())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void collectTextBoxParagraphs(XmlObject textBox, int textBoxIndex, List<TextBoxParagraph> out) {
        try (XmlCursor cursor = textBox.newCursor()) {
            if (!cursor.toFirstChild()) {
                return;
            }
            do {
                if (PARAGRAPH.equals(cursor.getName())) {
                    out.add(new TextBoxParagraph(cursor.getObject(), textBoxIndex));
                } else if (TABLE.equals(cursor.getName())) {
                    paragraphsOutsideNestedTextBoxes(cursor.getObject())
                            .forEach(paragraph -> out.add(new TextBoxParagraph(paragraph, textBoxIndex)));
                }
            } while (cursor.toNextSibling());
        }
    }

    private static List<XmlObject> paragraphsOutsideNestedTextBoxes(XmlObject root) {
        // A nested text box is collected on its own, so its paragraphs must not be reported again for the outer one
        var paragraphs = new ArrayList<XmlObject>();
        try (XmlCursor cursor = root.newCursor()) {
            var depth = 0;
            var token = cursor.currentTokenType();
            while (!token.isNone()) {
                if (token.isStart()) {
                    if (depth > 0 && TextBoxParagraph.TEXT_BOX_CONTENT.equals(cursor.getName())) {
                        cursor.toEndToken();
                    } else if (PARAGRAPH.equals(cursor.getName())) {
                        paragraphs.add(cursor.getObject());
                        cursor.toEndToken();
                    } else {
                        depth++;
                    }
                } else if (token.isEnd() && --depth <= 0) {
                    break;
                }
                token = cursor.toNextToken();
            }
        }
        return paragraphs;
    }

    public static List<IBodyElement> expandBodyElements(IBody body) {
        var elements = new ArrayList<IBodyElement>();
        forEachBodyElement(body, elements::add, sdt -> walkSdt(sdt, body, elements::add, elements::add));
        return elements;
    }

    public static List<XWPFRun> collectTextRuns(XWPFDocument document) {
        return collectParagraphs(document).stream()
                .flatMap(paragraph -> paragraph.getRuns().stream())
                .toList();
    }

    private static void collectParagraphs(IBody body, List<XWPFParagraph> paragraphs) {
        forEachBodyElement(
                body,
                element -> {
                    switch (element) {
                        case XWPFParagraph paragraph -> paragraphs.add(paragraph);
                        case XWPFTable table -> collectParagraphs(table, paragraphs);
                        default -> {}
                    }
                },
                sdt -> walkSdt(sdt, body, paragraphs::add, table -> collectParagraphs(table, paragraphs)));
    }

    private static void collectParagraphs(XWPFTable table, List<XWPFParagraph> paragraphs) {
        for (var row : table.getRows()) {
            for (var cell : row.getTableCells()) {
                collectParagraphs(cell, paragraphs);
            }
        }
    }

    private static void collectTableCells(IBody body, List<XWPFTableCell> cells) {
        forEachBodyElement(
                body,
                element -> {
                    if (element instanceof XWPFTable table) {
                        collectTableCells(table, cells);
                    }
                },
                sdt -> walkSdt(sdt, body, paragraph -> {}, table -> collectTableCells(table, cells)));
    }

    private static void collectTableCells(XWPFTable table, List<XWPFTableCell> cells) {
        for (var row : table.getRows()) {
            cells.addAll(row.getTableCells());
            for (var cell : row.getTableCells()) {
                collectTableCells(cell, cells);
            }
        }
    }

    private static void forEachBodyElement(
            IBody body, Consumer<IBodyElement> onElement, Consumer<CTSdtBlock> onContentControl) {
        // POI exposes a block-level content control only as an opaque XWPFSDT, so its content is read from the XML.
        // Body elements and CTSdtBlock entries keep the same relative order: the n-th XWPFSDT is the n-th CTSdtBlock.
        var sdtBlocks = sdtBlocksOf(body);
        var sdtIndex = 0;
        for (var element : body.getBodyElements()) {
            if (element instanceof XWPFSDT) {
                if (sdtIndex < sdtBlocks.size()) {
                    onContentControl.accept(sdtBlocks.get(sdtIndex));
                }
                sdtIndex++;
            } else {
                onElement.accept(element);
            }
        }
    }

    private static List<CTSdtBlock> sdtBlocksOf(IBody body) {
        return switch (body) {
            case XWPFDocument document -> document.getDocument().getBody().getSdtList();
            case XWPFHeaderFooter headerFooter -> headerFooter._getHdrFtr().getSdtList();
            case XWPFTableCell cell -> cell.getCTTc().getSdtList();
            default -> List.of();
        };
    }

    private static void walkSdt(
            CTSdtBlock sdt, IBody owner, Consumer<XWPFParagraph> onParagraph, Consumer<XWPFTable> onTable) {
        var content = sdt.getSdtContent();
        if (content == null) {
            return;
        }
        try (XmlCursor cursor = content.newCursor()) {
            if (!cursor.toFirstChild()) {
                return;
            }
            do {
                switch (cursor.getObject()) {
                    case CTP ctp -> onParagraph.accept(new XWPFParagraph(ctp, owner));
                    case CTTbl tbl -> onTable.accept(new XWPFTable(tbl, owner));
                    case CTSdtBlock nested -> walkSdt(nested, owner, onParagraph, onTable);
                    default -> {}
                }
            } while (cursor.toNextSibling());
        }
    }

    private static void forEachTextBox(XWPFDocument document, BiConsumer<IBody, CTTxbxContent> consumer) {
        forEachTextBox(document.getDocument(), txbx -> consumer.accept(document, txbx));
        for (var header : document.getHeaderList()) {
            forEachTextBox(header._getHdrFtr(), txbx -> consumer.accept(header, txbx));
        }
        for (var footer : document.getFooterList()) {
            forEachTextBox(footer._getHdrFtr(), txbx -> consumer.accept(footer, txbx));
        }
    }

    private static void forEachTextBox(XmlObject root, Consumer<CTTxbxContent> consumer) {
        try (XmlCursor cursor = root.newCursor()) {
            while (cursor.hasNextToken()) {
                if (cursor.isStart() && cursor.getObject() instanceof CTTxbxContent txbx) {
                    consumer.accept(txbx);
                }
                cursor.toNextToken();
            }
        }
    }

    public static List<Cell> collectCells(Workbook workbook) {
        var cells = new ArrayList<Cell>();
        for (Sheet sheet : workbook) {
            for (Row row : sheet) {
                for (Cell cell : row) {
                    if (cell.getCellType() == CellType.STRING) {
                        cells.add(cell);
                    }
                }
            }
        }
        return cells;
    }

    public static List<Comment> collectComments(Workbook workbook) {
        var comments = new ArrayList<Comment>();
        for (Sheet sheet : workbook) {
            for (Row row : sheet) {
                for (Cell cell : row) {
                    var comment = cell.getCellComment();
                    if (comment != null) {
                        comments.add(comment);
                    }
                }
            }
        }
        return comments;
    }

    public static List<Header> collectHeaders(Workbook workbook) {
        var headers = new ArrayList<Header>();
        for (Sheet sheet : workbook) {
            if (hasText(sheet.getHeader())) {
                headers.add(sheet.getHeader());
            }
        }
        return headers;
    }

    public static List<Footer> collectFooters(Workbook workbook) {
        var footers = new ArrayList<Footer>();
        for (Sheet sheet : workbook) {
            if (hasText(sheet.getFooter())) {
                footers.add(sheet.getFooter());
            }
        }
        return footers;
    }

    public static List<XSSFSimpleShape> collectTextShapes(Workbook workbook) {
        if (!(workbook instanceof XSSFWorkbook)) {
            throw new UnsupportedOperationException("Only XSSFWorkbook (.xlsx) is supported.");
        }
        var shapes = new ArrayList<XSSFSimpleShape>();
        for (Sheet sheet : workbook) {
            var drawing = ((XSSFSheet) sheet).getDrawingPatriarch();
            if (drawing != null) {
                collectExcelTextShapes(drawing.getShapes(), shapes);
            }
        }
        return shapes;
    }

    private static void collectExcelTextShapes(List<XSSFShape> shapes, List<XSSFSimpleShape> collectors) {
        for (var shape : shapes) {
            switch (shape) {
                case XSSFShapeGroup group -> {
                    var children = new ArrayList<XSSFShape>();
                    group.iterator().forEachRemaining(children::add);
                    collectExcelTextShapes(children, collectors);
                }
                case XSSFSimpleShape simpleShape -> {
                    var text = simpleShape.getText();
                    if (text != null && !text.isBlank()) {
                        collectors.add(simpleShape);
                    }
                }
                default -> {}
            }
        }
    }

    public static List<XSLFTextShape> collectTextShapes(XMLSlideShow document) {
        var shapes = new ArrayList<XSLFTextShape>();
        for (var slide : document.getSlides()) {
            collectPowerPointTextShapes(slide.getShapes(), shapes);
            var notes = slide.getNotes();
            if (notes != null) {
                collectPowerPointTextShapes(notes.getShapes(), shapes);
            }
        }
        for (var master : document.getSlideMasters()) {
            collectPowerPointTextShapes(master.getShapes(), shapes);
            for (var layout : master.getSlideLayouts()) {
                collectPowerPointTextShapes(layout.getShapes(), shapes);
            }
        }
        return shapes;
    }

    public static List<XSLFTextShape> collectSlideTextShapes(XMLSlideShow document) {
        var shapes = new ArrayList<XSLFTextShape>();
        for (var slide : document.getSlides()) {
            collectPowerPointTextShapes(slide.getShapes(), shapes);
        }
        return shapes;
    }

    public static List<XSLFTableCell> collectSlideTableCells(XMLSlideShow document) {
        var cells = new ArrayList<XSLFTableCell>();
        for (var slide : document.getSlides()) {
            collectPowerPointTableCells(slide.getShapes(), cells);
        }
        return cells;
    }

    public static List<XSLFTableCell> collectTableCells(XMLSlideShow document) {
        var cells = new ArrayList<XSLFTableCell>();
        for (var slide : document.getSlides()) {
            collectPowerPointTableCells(slide.getShapes(), cells);
            var notes = slide.getNotes();
            if (notes != null) {
                collectPowerPointTableCells(notes.getShapes(), cells);
            }
        }
        for (var master : document.getSlideMasters()) {
            collectPowerPointTableCells(master.getShapes(), cells);
            for (var layout : master.getSlideLayouts()) {
                collectPowerPointTableCells(layout.getShapes(), cells);
            }
        }
        return cells;
    }

    private static void collectPowerPointTextShapes(List<XSLFShape> shapes, List<XSLFTextShape> collectors) {
        for (var shape : shapes) {
            switch (shape) {
                case XSLFGroupShape group -> collectPowerPointTextShapes(group.getShapes(), collectors);
                case XSLFTextShape textShape -> {
                    if (!textShape.getText().isBlank()) {
                        collectors.add(textShape);
                    }
                }
                default -> {}
            }
        }
    }

    private static void collectPowerPointTableCells(List<XSLFShape> shapes, List<XSLFTableCell> collectors) {
        for (var shape : shapes) {
            switch (shape) {
                case XSLFGroupShape group -> collectPowerPointTableCells(group.getShapes(), collectors);
                case XSLFTable table -> {
                    for (var row : table.getRows()) {
                        collectors.addAll(row.getCells());
                    }
                }
                default -> {}
            }
        }
    }

    public static String keepSurroundingWhitespace(String original, String replacement) {
        if (original == null || original.isBlank()) {
            return replacement;
        }
        var lead = original.substring(
                0, original.length() - original.stripLeading().length());
        var trail = original.substring(original.stripTrailing().length());
        return lead + replacement + trail;
    }

    private static boolean hasText(HeaderFooter headerFooter) {
        return hasText(headerFooter.getLeft()) || hasText(headerFooter.getCenter()) || hasText(headerFooter.getRight());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
