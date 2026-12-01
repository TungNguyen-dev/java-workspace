package tungnn.tutor.java.tool.hub.plugin.meddoc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.pf4j.Extension;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.meddoc.core.Step;
import tungnn.tutor.java.tool.meddoc.core.ErrorUtils;
import tungnn.tutor.java.tool.meddoc.core.quality.GateResult;
import tungnn.tutor.java.tool.meddoc.core.quality.QualityGateException;
import tungnn.tutor.java.tool.meddoc.llm.ChatSpecUtils;
import tungnn.tutor.java.tool.meddoc.llm.StepChats;
import tungnn.tutor.java.tool.meddoc.service.MedDocRunException;
import tungnn.tutor.java.tool.meddoc.service.MedDocTranslationRequest;
import tungnn.tutor.java.tool.meddoc.service.MedDocTranslationService;
import tungnn.tutor.java.tool.meddoc.service.report.MedDocReport;

@Extension
public class MedDocTranslateTool implements ToolExtension {

    private static final String DOCX_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final String MARKDOWN_TYPE = "text/markdown";
    private static final List<String> SUPPORTED = List.of(".docx", ".md", ".markdown", ".txt");
    private static final String LANGUAGE_TYPE = languageType();
    private static final String STEP_PREFIX = "step-";
    private static final String LLM_PREFIX = "llm-";

    private volatile MedLlmClientFactory factory;

    private static String languageType() {
        StringBuilder sb = new StringBuilder("enum:");
        for (LanguageCode c : LanguageCode.values()) {
            if (sb.length() > 5) sb.append('|');
            sb.append(c.name());
        }
        return sb.toString();
    }

    private static Path dataDir(ToolContext ctx) {
        return ctx != null && ctx.dataDir() != null
                ? ctx.dataDir()
                : Path.of(System.getProperty("java.io.tmpdir"), "med-doc-trans");
    }

    private static String safeFileName(String filename) {
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        String name = filename.substring(slash + 1).replaceAll("[<>:\"/\\\\|?\\x00-\\x1F]", "_");
        return name.isBlank() ? "document" : name;
    }

    private static boolean supported(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        return SUPPORTED.stream().anyMatch(lower::endsWith);
    }

    private static void deleteRecursively(Path dir) {
        if (!Files.exists(dir)) return;
        try (var s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
        }
    }

    private static String rootMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String msg = root.getMessage();
        return root.getClass().getSimpleName() + (msg == null || msg.isBlank() ? "" : ": " + msg);
    }

    @Override
    public void init(ToolContext ctx) {
        var dir = dataDir(ctx).toAbsolutePath();
        // The parent is the hub data root, so one llm.properties there serves every plugin
        factory = ctx != null && ctx.dataDir() != null
                ? new MedLlmClientFactory(dir, dir.getParent())
                : new MedLlmClientFactory(dir);
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "med-doc-trans",
                "Medical Document Translator",
                "Convert a Dong y textbook (.docx/.md/.txt) to Markdown, fix OCR errors, translate it with an LLM"
                        + " and get a DOCX plus a report of doubtful passages",
                "translation",
                ToolLayout.FILE);
    }

    private static final String LLM_STEP_HINT = "Empty = use the provider above.\n"
            + "Format: provider[:model], or claude-cli[:model][@effort] (effort: low, medium, high, xhigh, max)\n"
            + "Examples: deepseek | deepseek:deepseek-reasoner | anthropic:claude-sonnet-5-5 | claude-cli:opus@high";

    private static String stepHint(Step step) {
        return switch (step) {
            case TEXT_CORRECT -> "Fix OCR and spelling errors in the source text";
            case STRUCTURE_SOURCE -> "Rebuild headings and structure of the source";
            case TRANSLATE -> "Translate the document";
            case POLISH_TARGET -> "Polish the translated text";
            case FORMAT_TARGET -> "Normalize the formatting of the translation";
            case CHECK_DOSES -> "Check drug doses and units in the translation";
            case EXPORT -> "Write the final output file";
            default -> null;
        };
    }

    @Override
    public List<ParamSpec> params() {
        var params = new ArrayList<ParamSpec>();
        params.add(new ParamSpec("file", "file", true, "Document", null, "Supported: .docx, .md, .txt"));
        params.add(new ParamSpec("targetLang", LANGUAGE_TYPE, true, "Translate to", LanguageCode.VI.name(), null));
        params.add(new ParamSpec(
                "provider",
                MedLlmClientFactory.providerParamType(),
                true,
                "LLM provider",
                factory().defaultProvider(),
                "Default: DOCTRANS_TRANSLATOR_PROVIDER, else the first provider whose API key is set"
                        + " (e.g. DEEPSEEK_API_KEY, ANTHROPIC_API_KEY).\n"
                        + "claude-cli needs no key, it uses the local Claude Code login.\n"
                        + "Used by every step without its own LLM under Advanced; DOCTRANS_LLM_<STEP> variables"
                        + " do not apply here.\n"
                        + factory().configHint()));
        for (Step step : Step.values()) {
            if (step.selectable()) {
                params.add(new ParamSpec(
                        STEP_PREFIX + step.cliName(),
                        "boolean",
                        false,
                        step.cliName(),
                        "true",
                        stepHint(step),
                        "Steps"));
            }
        }
        boolean firstLlmStep = true;
        for (Step step : Step.values()) {
            if (step.usesLlm()) {
                params.add(new ParamSpec(
                        LLM_PREFIX + step.cliName(),
                        "string",
                        false,
                        "LLM: " + step.cliName(),
                        null,
                        firstLlmStep ? LLM_STEP_HINT : null,
                        ParamSpec.ADVANCED));
                firstLlmStep = false;
            }
        }
        params.add(new ParamSpec(
                "cache",
                "enum:ON|OFF|REFRESH",
                false,
                "Cache",
                CacheMode.ON.name(),
                "ON reuses finished LLM answers and steps. REFRESH asks the LLM again and stores the new answers.",
                ParamSpec.ADVANCED));
        params.add(new ParamSpec(
                "zipOutputs",
                "boolean",
                false,
                "Zip outputs",
                "true",
                "Return a zip of every step output and the report. Unchecked = only the final file."));
        return params;
    }

    static Map<String, String> llmOverrides(String provider, Map<String, Object> in) throws ToolException {
        var overrides = new LinkedHashMap<String, String>();
        overrides.put(ChatSpecUtils.DEFAULT_KEY, provider);
        for (Step step : Step.values()) {
            if (!step.usesLlm()) {
                continue;
            }
            // every step gets an override, so a DOCTRANS_LLM_<STEP> variable cannot replace what the form shows
            var spec = in.get(LLM_PREFIX + step.cliName()) instanceof String raw && !raw.isBlank()
                    ? raw.strip()
                    : provider;
            try {
                ChatSpecUtils.checkOverride(step.cliName(), spec);
            } catch (IllegalArgumentException e) {
                throw new ToolException("Invalid LLM for " + step.cliName() + ": " + e.getMessage(), e);
            }
            overrides.put(step.cliName(), spec);
        }
        return overrides;
    }

    static String resultMessage(MedDocReport report) {
        var warnings = report.warnings();
        if (warnings.isEmpty()) {
            return report.render();
        }
        return "WARNING: " + warnings.stream().map(GateResult::render).collect(Collectors.joining("; ")) + "\n\n"
                + report.render();
    }

    private static ToolResult failureResult(Path runDir, String message, RuntimeException cause)
            throws ToolException {
        try {
            var result = archive(runDir, runDir.getFileName().toString(), message);
            return ToolResult.incomplete(result.data(), result.message());
        } catch (IOException | RuntimeException io) {
            cause.addSuppressed(io);
            throw new ToolException(message, cause);
        }
    }

    static ToolResult successResult(MedDocReport report, String message, boolean zip) throws IOException {
        try {
            return zip ? archive(report.runDir(), report.sourceName(), message) : singleFile(report, message);
        } catch (IOException | RuntimeException first) {
            try {
                var note = message + "\n\nNOTE: packaging as " + (zip ? "a zip" : "a single file") + " failed ("
                        + ErrorUtils.describe(first) + "), returned the other form instead.";
                return zip ? singleFile(report, note) : archive(report.runDir(), report.sourceName(), note);
            } catch (IOException | RuntimeException second) {
                first.addSuppressed(second);
                throw first;
            }
        }
    }

    private static ToolResult singleFile(MedDocReport report, String message) throws IOException {
        var output = report.outputDocx() != null ? report.outputDocx() : report.finalFile();
        var contentType = report.outputDocx() != null ? DOCX_TYPE : MARKDOWN_TYPE;
        return new ToolResult(
                true, new ToolFile(output.getFileName().toString(), contentType, Files.readAllBytes(output)), message);
    }

    private static ToolResult archive(Path runDir, String name, String message) throws IOException {
        return new ToolResult(
                true,
                new ToolFile(name + "-med-doc-trans.zip", "application/zip", RunArchiveUtils.zip(runDir)),
                message);
    }

    private static CacheMode cacheMode(Object value) throws ToolException {
        if (value == null || value.toString().isBlank()) {
            return CacheMode.ON;
        }
        try {
            return CacheMode.parse(value.toString());
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
    }

    private static Set<Step> selectedSteps(Map<String, Object> in) throws ToolException {
        Set<Step> steps = EnumSet.noneOf(Step.class);
        for (Step step : Step.values()) {
            if (step.selectable() && !Boolean.FALSE.equals(in.get(STEP_PREFIX + step.cliName()))) {
                steps.add(step);
            }
        }
        if (steps.isEmpty()) {
            throw new ToolException("Select at least one step to run");
        }
        return steps;
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        if (!(in.get("file") instanceof ToolFile file) || file.filename() == null) {
            throw new ToolException("Please provide the document to translate.");
        }
        if (!supported(file.filename())) {
            throw new ToolException("Unsupported file '" + file.filename() + "'. Supported: .docx, .md, .txt");
        }
        LanguageCode target;
        try {
            target = LanguageCode.valueOf(String.valueOf(in.get("targetLang")).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ToolException("Unsupported language: " + in.get("targetLang"), e);
        }
        String provider = in.get("provider") == null
                ? factory().defaultProvider()
                : in.get("provider").toString();
        Set<Step> steps = selectedSteps(in);
        CacheMode cache = cacheMode(in.get("cache"));

        Path data = dataDir(ctx);
        Path jobDir = data.resolve("jobs").resolve(UUID.randomUUID().toString());
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(MedDocTranslateTool.class.getClassLoader());
        try {
            Files.createDirectories(jobDir);
            Path input = jobDir.resolve(safeFileName(file.filename()));
            Files.write(input, file.content());
            var lookup = factory().lookup();
            var specs = ChatSpecUtils.resolve(llmOverrides(provider, in), lookup);
            var service = new MedDocTranslationService(StepChats.of(specs, lookup));
            var request = new MedDocTranslationRequest(input, target, data.resolve("runs"), steps)
                    .withCache(cache, data.resolve("cache"));
            var report = service.run(request);
            return successResult(report, resultMessage(report), !Boolean.FALSE.equals(in.get("zipOutputs")));
        } catch (ToolException e) {
            throw e;
        } catch (QualityGateException e) {
            return failureResult(
                    e.runDir(),
                    "QUALITY GATE FAILED: " + e.getMessage() + (e.report() == null ? "" : "\n\n" + e.report()),
                    e);
        } catch (MedDocRunException e) {
            return failureResult(
                    e.runDir(),
                    "TRANSLATION FAILED: " + e.getMessage() + (e.report() == null ? "" : "\n\n" + e.report()),
                    e);
        } catch (IllegalArgumentException e) {
            throw new ToolException(
                    "Incomplete LLM configuration or input: " + e.getMessage() + ". "
                            + factory().configHint(),
                    e);
        } catch (Exception e) {
            throw new ToolException("Translation failed: " + rootMessage(e), e);
        } catch (LinkageError e) {
            throw new ToolException("Library compatibility error in plugin: " + rootMessage(e), e);
        } finally {
            thread.setContextClassLoader(previous);
            deleteRecursively(jobDir);
        }
    }

    private MedLlmClientFactory factory() {
        MedLlmClientFactory f = factory;
        if (f == null) {
            synchronized (this) {
                f = factory;
                if (f == null) {
                    f = new MedLlmClientFactory(dataDir(null));
                    factory = f;
                }
            }
        }
        return f;
    }
}
