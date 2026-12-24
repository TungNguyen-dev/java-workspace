package tungnn.tutor.java.tool.docconverter;

import tungnn.tutor.java.infra.document.converter.MarkdownDocxConverterUtils;

public record DocxStyle(String bodyFont, int bodySizePt) {

    public static DocxStyle defaults() {
        var options = MarkdownDocxConverterUtils.Options.defaults();
        return new DocxStyle(options.bodyFont(), options.bodySizePt());
    }
}
