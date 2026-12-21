package tungnn.tutor.java.infra.document.adapter.office;

import java.util.ArrayList;
import java.util.List;
import javax.xml.namespace.QName;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;

public final class TextBoxParagraph {
    static final String WORD_NAMESPACE = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    static final QName TEXT_BOX_CONTENT = new QName(WORD_NAMESPACE, "txbxContent");

    private static final QName RUN = new QName(WORD_NAMESPACE, "r");
    private static final QName TEXT = new QName(WORD_NAMESPACE, "t");
    private static final QName XML_SPACE = new QName("http://www.w3.org/XML/1998/namespace", "space");

    private final XmlObject element;
    private final int textBoxIndex;

    TextBoxParagraph(XmlObject element, int textBoxIndex) {
        this.element = element;
        this.textBoxIndex = textBoxIndex;
    }

    public int textBoxIndex() {
        return textBoxIndex;
    }

    public String getText() {
        var sb = new StringBuilder();
        for (var text : textElements()) {
            try (XmlCursor cursor = text.newCursor()) {
                sb.append(cursor.getTextValue());
            }
        }
        return sb.toString();
    }

    public void setText(String content) {
        var texts = textElements();
        if (texts.isEmpty()) {
            try (XmlCursor cursor = element.newCursor()) {
                cursor.toEndToken();
                cursor.beginElement(RUN);
                cursor.beginElement(TEXT);
                cursor.insertAttributeWithValue(XML_SPACE, "preserve");
                cursor.insertChars(content);
            }
            return;
        }
        // The first text element keeps its run formatting; the others are emptied instead of removed so that any
        // other run content (tabs, drawings) survives.
        for (var i = 0; i < texts.size(); i++) {
            try (XmlCursor cursor = texts.get(i).newCursor()) {
                cursor.setTextValue(i == 0 ? content : "");
                if (i == 0) {
                    cursor.setAttributeText(XML_SPACE, "preserve");
                }
            }
        }
    }

    private List<XmlObject> textElements() {
        var result = new ArrayList<XmlObject>();
        try (XmlCursor cursor = element.newCursor()) {
            var depth = 0;
            var token = cursor.currentTokenType();
            while (true) {
                if (token.isStart()) {
                    // Text of a text box nested in this paragraph belongs to that text box, not to this paragraph
                    if (depth > 0 && TEXT_BOX_CONTENT.equals(cursor.getName())) {
                        cursor.toEndToken();
                    } else {
                        if (TEXT.equals(cursor.getName())) {
                            result.add(cursor.getObject());
                        }
                        depth++;
                    }
                } else if (token.isEnd() && --depth == 0) {
                    break;
                }
                token = cursor.toNextToken();
                if (token.isNone()) {
                    break;
                }
            }
        }
        return result;
    }
}
