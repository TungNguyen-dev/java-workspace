package tungnn.tutor.java.tool.hub.plugin.docconv;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.pf4j.Extension;
import tungnn.tutor.java.tool.docconverter.DocumentConverterUtils;
import tungnn.tutor.java.tool.docconverter.DocxStyle;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;

@Extension
public class MarkdownToDocxTool implements ToolExtension {
    private static final String DOCX_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    private static DocxStyle style(Map<String, Object> in) throws ToolException {
        DocxStyle d = DocxStyle.defaults();
        String font = in.get("bodyFont") == null
                ? d.bodyFont()
                : in.get("bodyFont").toString().strip();
        int size = d.bodySizePt();
        if (in.get("bodySize") instanceof BigDecimal n) {
            try {
                size = n.intValueExact();
            } catch (ArithmeticException e) {
                throw new ToolException("Font size must be a whole number between 6 and 72 pt");
            }
            if (size < 6 || size > 72) throw new ToolException("Font size must be between 6 and 72 pt");
        }
        return new DocxStyle(font, size);
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "markdown-to-docx",
                "Markdown → DOCX",
                "Create a Word (.docx) document from Markdown: upload an .md file or paste the content",
                "document",
                ToolLayout.FILE);
    }

    @Override
    public List<ParamSpec> params() {
        DocxStyle d = DocxStyle.defaults();
        return List.of(
                new ParamSpec(
                        "file", "file", false, "Markdown file", null, "Leave empty if you paste the content below"),
                new ParamSpec("markdown", "text", false, "Or paste Markdown content"),
                new ParamSpec("filename", "string", false, "Result file name", "document"),
                new ParamSpec("bodyFont", "string", false, "Font", d.bodyFont()),
                new ParamSpec("bodySize", "number", false, "Font size (pt)", String.valueOf(d.bodySizePt())));
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        ToolFile file = (ToolFile) in.get("file");
        String markdown;
        String name;
        if (file != null) {
            ConverterSupport.requireExtension(file, ".md", ".markdown", ".txt");
            markdown = new String(file.content(), StandardCharsets.UTF_8);
            name = ConverterSupport.baseName(file.filename());
        } else if (in.get("markdown") != null) {
            markdown = in.get("markdown").toString();
            name = in.get("filename") == null
                    ? "document"
                    : ConverterSupport.baseName(in.get("filename").toString());
        } else {
            throw new ToolException("Upload an .md file or paste Markdown content");
        }
        DocxStyle style = style(in);
        byte[] docx =
                ConverterSupport.withPluginClassLoader(() -> DocumentConverterUtils.markdownToDocx(markdown, style));
        if (ctx != null) ctx.logger().info("md→docx {} ({} chars → {} bytes)", name, markdown.length(), docx.length);
        return ToolResult.ok(new ToolFile(name + ".docx", DOCX_TYPE, docx));
    }
}
