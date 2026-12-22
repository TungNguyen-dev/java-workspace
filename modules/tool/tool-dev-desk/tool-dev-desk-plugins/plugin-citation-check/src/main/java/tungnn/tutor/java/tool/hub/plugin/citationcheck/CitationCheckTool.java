package tungnn.tutor.java.tool.hub.plugin.citationcheck;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.pf4j.Extension;
import tungnn.tutor.java.tool.citationcheck.CitationCheckService;
import tungnn.tutor.java.tool.citationcheck.model.VerifyStatus;
import tungnn.tutor.java.tool.citationcheck.report.CitationReportXlsxUtils;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;

@Extension
public class CitationCheckTool implements ToolExtension {

    private static final String XLSX_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final List<String> SUPPORTED = List.of(".docx", ".md", ".markdown", ".txt");

    private final CitationCheckService service;

    public CitationCheckTool() {
        this(null);
    }

    CitationCheckTool(CitationCheckService service) {
        this.service = service;
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "citation-check",
                "Citation Checker",
                "Check the citations of a document against its reference list and the online sources",
                "document",
                ToolLayout.FILE);
    }

    @Override
    public List<ParamSpec> params() {
        return List.of(
                new ParamSpec("file", "file", true, "Document", null, "Supported: .docx, .md, .markdown, .txt"),
                new ParamSpec(
                        "online",
                        "boolean",
                        false,
                        "Verify online",
                        "true",
                        "Look up every reference in Crossref or at its URL. Without it only the in-text citations and"
                                + " the reference list are compared."));
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        if (!(in.get("file") instanceof ToolFile file) || file.filename() == null) {
            throw new ToolException("Please provide the document to check.");
        }
        var lowerName = file.filename().toLowerCase(Locale.ROOT);
        if (SUPPORTED.stream().noneMatch(lowerName::endsWith)) {
            throw new ToolException(
                    "Unsupported file '" + file.filename() + "'. Supported: .docx, .md, .markdown, .txt");
        }
        var online = !"false".equalsIgnoreCase(String.valueOf(in.get("online")));
        return PluginClassLoaderUtils.withPluginClassLoader(CitationCheckTool.class, () -> {
            var report = (service != null ? service : CitationCheckService.create())
                    .check(file.filename(), file.content(), online);
            var message = "%d references, %d citations, OK %d / NG %d / UNVERIFIED %d, %d internal issues"
                    .formatted(
                            report.references().size(),
                            report.occurrences().size(),
                            report.count(VerifyStatus.OK),
                            report.count(VerifyStatus.NG),
                            report.count(VerifyStatus.UNVERIFIED),
                            report.issues().size());
            return new ToolResult(
                    true,
                    new ToolFile(
                            baseName(file.filename()) + ".citations.xlsx",
                            XLSX_TYPE,
                            CitationReportXlsxUtils.write(report)),
                    message);
        });
    }

    private static String baseName(String filename) {
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        var name = filename.substring(slash + 1).replaceAll("[<>:\"/\\\\|?*\\x00-\\x1F]", "_");
        int dot = name.lastIndexOf('.');
        var base = dot > 0 ? name.substring(0, dot) : name;
        return base.isBlank() ? "document" : base;
    }
}
