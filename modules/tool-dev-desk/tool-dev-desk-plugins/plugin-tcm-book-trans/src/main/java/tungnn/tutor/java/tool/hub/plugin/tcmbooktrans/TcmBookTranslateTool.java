package tungnn.tutor.java.tool.hub.plugin.tcmbooktrans;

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
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.tcmbooktrans.core.ErrorUtils;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GatePolicy;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.QualityGateException;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.ClaudeSkillTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.llm.ChatSpecUtils;
import tungnn.tutor.java.tool.tcmbooktrans.llm.StepChats;
import tungnn.tutor.java.tool.tcmbooktrans.service.ClaudeEngineSettings;
import tungnn.tutor.java.tool.tcmbooktrans.service.TcmBookRunException;
import tungnn.tutor.java.tool.tcmbooktrans.service.TcmBookTranslationRequest;
import tungnn.tutor.java.tool.tcmbooktrans.service.TcmBookTranslationService;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookBatchReport;
import tungnn.tutor.java.tool.tcmbooktrans.service.report.TcmBookReport;

@Extension
public class TcmBookTranslateTool implements ToolExtension {

    private static final String DOCX_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final String MARKDOWN_TYPE = "text/markdown";
    private static final List<String> SUPPORTED = List.of(".docx", ".md", ".markdown", ".txt");
    private static final String LANGUAGE_TYPE = languageType();
    private static final String STEP_PREFIX = "step-";
    private static final String LLM_PREFIX = "llm-";
    private static final String CLAUDE_SKILL_MODEL = "claudeSkillModel";

    private volatile TcmLlmClientFactory factory;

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
                : Path.of(System.getProperty("java.io.tmpdir"), "tcm-book-trans");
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

    private static List<ToolFile> inputFiles(Object value) throws ToolException {
        // a pipeline step hands over a single file, the upload form a list
        List<?> raw = value instanceof List<?> list ? list : value == null ? List.of() : List.of(value);
        if (raw.isEmpty() || !raw.stream().allMatch(item -> item instanceof ToolFile file && file.filename() != null)) {
            throw new ToolException("Please provide the document to translate.");
        }
        var files = raw.stream().map(ToolFile.class::cast).toList();
        var unsupported = files.stream()
                .map(ToolFile::filename)
                .filter(name -> !supported(name))
                .map(name -> "'" + name + "'")
                .collect(Collectors.joining(", "));
        if (!unsupported.isEmpty()) {
            throw new ToolException("Unsupported file " + unsupported + ". Supported: .docx, .md, .txt");
        }
        return files;
    }

    private static List<Path> writeInputs(Path jobDir, List<ToolFile> files) throws IOException {
        var paths = new ArrayList<Path>();
        for (int i = 0; i < files.size(); i++) {
            // one folder per file, so equal names do not overwrite each other and reports keep the real name
            var folder = Files.createDirectories(jobDir.resolve(String.valueOf(i + 1)));
            var path = folder.resolve(safeFileName(files.get(i).filename()));
            Files.write(path, files.get(i).content());
            paths.add(path);
        }
        return paths;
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
                ? new TcmLlmClientFactory(dir, dir.getParent())
                : new TcmLlmClientFactory(dir);
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "tcm-book-trans",
                "TCM Book Translator",
                "Convert Dong y textbooks (.docx/.md/.txt) to Markdown, fix OCR errors, translate them with an LLM"
                        + " and get a DOCX per file plus a report of doubtful passages",
                "translation",
                ToolLayout.FILE);
    }

    private static final String LLM_STEP_HINT = "Empty = use the provider above.\n"
            + "Format: provider[:model], or claude-cli[:model][@effort] (effort: low, medium, high, xhigh, max)\n"
            + "Examples: deepseek | deepseek:deepseek-v4-pro | anthropic:claude-sonnet-5-5 | claude-cli:opus@high";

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
        // the form shows no hints; MCP clients cannot see them there, so the formats go into the MCP schema instead
        var params = new ArrayList<ParamSpec>();
        params.add(new ParamSpec("file", "files", true, "Documents").withMcpHint("One or more .docx, .md, .txt files"));
        params.add(new ParamSpec("targetLang", LANGUAGE_TYPE, true, "Translate to", LanguageCode.VI.name()));
        params.add(new ParamSpec(
                        "provider",
                        TcmLlmClientFactory.providerParamType(),
                        true,
                        "LLM provider",
                        factory().defaultProvider())
                .withMcpHint("Default: DOCTRANS_TRANSLATOR_PROVIDER, else the first provider whose API key is set"
                        + " (e.g. DEEPSEEK_API_KEY, ANTHROPIC_API_KEY).\n"
                        + "claude-cli needs no key, it uses the local Claude Code login.\n"
                        + "Used by every step without its own LLM under Advanced; DOCTRANS_LLM_<STEP> variables"
                        + " do not apply here.\n"
                        + factory().configHint()));
        params.add(new ParamSpec(
                        "translateEngine",
                        "enum:LLM|CLAUDE_SKILL|CLAUDE_SESSION",
                        false,
                        "Translate engine",
                        defaultEngineName())
                .withMcpHint("Default: " + TranslateEngine.ENV + ", else LLM. The choice here always wins.\n"
                        + "LLM translates in chunks with the LLM settings of this form.\n"
                        + "CLAUDE_SKILL runs the Claude CLI skill (" + ClaudeSkillTranslator.SKILL_ENV
                        + ") on the whole file; text-correct and polish-target are skipped.\n"
                        + "CLAUDE_SESSION translates in sections like LLM, but sends them one after another in a"
                        + " single Claude CLI session so the context is kept; polish-target is skipped."));
        params.add(new ParamSpec(
                        CLAUDE_SKILL_MODEL, "string", false, "Claude skill model", null, null, ParamSpec.ADVANCED)
                .withMcpHint("Used when the engine is CLAUDE_SKILL or CLAUDE_SESSION. Format: model[@effort],"
                        + " e.g. opus@high.\n"
                        + "Empty = " + ClaudeSkillTranslator.MODEL_ENV + " / " + ClaudeSkillTranslator.EFFORT_ENV
                        + ", then CLAUDE_CLI_MODEL / CLAUDE_CLI_EFFORT."));
        for (Step step : Step.values()) {
            if (step.selectable()) {
                params.add(new ParamSpec(
                                STEP_PREFIX + step.cliName(), "boolean", false, step.cliName(), "true", null, "Steps")
                        .withMcpHint(stepHint(step)));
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
                                null,
                                ParamSpec.ADVANCED)
                        .withMcpHint(firstLlmStep ? LLM_STEP_HINT : null));
                firstLlmStep = false;
            }
        }
        params.add(new ParamSpec(
                        "cache", "enum:ON|OFF|REFRESH", false, "Cache", CacheMode.ON.name(), null, ParamSpec.ADVANCED)
                .withMcpHint("ON reuses finished LLM answers and steps."
                        + " REFRESH asks the LLM again and stores the new answers."));
        params.add(new ParamSpec("zipOutputs", "boolean", false, "Zip outputs", "true")
                .withMcpHint("Return a zip of every step output and the report. Unchecked = only the final file."));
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

    static String resultMessage(TcmBookReport report) {
        var warnings = report.warnings();
        if (warnings.isEmpty()) {
            return report.render();
        }
        return "WARNING: " + warnings.stream().map(GateResult::render).collect(Collectors.joining("; ")) + "\n\n"
                + report.render();
    }

    private static ToolResult failureResult(Path runDir, String message, RuntimeException cause) throws ToolException {
        try {
            var result = archive(runDir, runDir.getFileName().toString(), message);
            return ToolResult.incomplete(result.data(), result.message());
        } catch (IOException | RuntimeException io) {
            cause.addSuppressed(io);
            throw new ToolException(message, cause);
        }
    }

    static ToolResult successResult(TcmBookReport report, String message, boolean zip) throws IOException {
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

    static ToolResult batchResult(TcmBookBatchReport batch, boolean zip) throws ToolException {
        var message = batchMessage(batch);
        ToolFile archive;
        try {
            archive = batchArchive(batch, zip);
        } catch (IOException | RuntimeException first) {
            try {
                archive = batchArchive(batch, !zip);
                message += "\n\nNOTE: packaging " + (zip ? "all outputs" : "the final files") + " failed ("
                        + ErrorUtils.describe(first) + "), returned the other form instead.";
            } catch (IOException | RuntimeException second) {
                first.addSuppressed(second);
                throw new ToolException(
                        "Packaging failed, the outputs are in " + batch.batchDir() + "\n\n" + message, first);
            }
        }
        return batch.failures().isEmpty()
                ? new ToolResult(true, archive, message)
                : ToolResult.incomplete(archive, message);
    }

    private static String batchMessage(TcmBookBatchReport batch) {
        if (!batch.failures().isEmpty()) {
            return "WARNING: %d/%d files failed\n\n%s"
                    .formatted(batch.failures().size(), batch.items().size(), batch.render());
        }
        return batch.hasWarnings() ? "WARNING: some files need a review\n\n" + batch.render() : batch.render();
    }

    private static ToolFile batchArchive(TcmBookBatchReport batch, boolean allOutputs) throws IOException {
        var name = "batch-%d-files-tcm-book-trans.zip".formatted(batch.items().size());
        var content = allOutputs ? RunArchiveUtils.zip(batch.batchDir()) : RunArchiveUtils.zip(finalFiles(batch));
        return new ToolFile(name, "application/zip", content);
    }

    private static Map<String, Path> finalFiles(TcmBookBatchReport batch) {
        var entries = new LinkedHashMap<String, Path>();
        var report = batch.batchDir().resolve(TcmBookBatchReport.FILE_NAME);
        if (Files.exists(report)) {
            entries.put(TcmBookBatchReport.FILE_NAME, report);
        }
        for (int i = 0; i < batch.items().size(); i++) {
            var prefix = "%02d-".formatted(i + 1);
            switch (batch.items().get(i)) {
                case TcmBookBatchReport.Succeeded done -> {
                    var output = outputOf(done.report());
                    entries.put(prefix + output.getFileName(), output);
                    var fileReport = done.runDir().resolve("report.md");
                    if (Files.exists(fileReport)) {
                        entries.put(prefix + "report.md", fileReport);
                    }
                }
                // a failed file keeps its whole run folder, the partial outputs are needed to find the cause
                case TcmBookBatchReport.Failed failed -> {
                    // the folder is missing when it could not even be created
                    if (Files.isDirectory(failed.runDir())) {
                        entries.put(
                                prefix + "failed-" + SourceMarkdownUtils.baseName(failed.source()), failed.runDir());
                    }
                }
            }
        }
        return entries;
    }

    private static Path outputOf(TcmBookReport report) {
        return report.outputDocx() != null ? report.outputDocx() : report.finalFile();
    }

    private static ToolResult singleFile(TcmBookReport report, String message) throws IOException {
        var output = outputOf(report);
        var contentType = report.outputDocx() != null ? DOCX_TYPE : MARKDOWN_TYPE;
        return new ToolResult(
                true, new ToolFile(output.getFileName().toString(), contentType, Files.readAllBytes(output)), message);
    }

    private static ToolResult archive(Path runDir, String name, String message) throws IOException {
        return new ToolResult(
                true,
                new ToolFile(name + "-tcm-book-trans.zip", "application/zip", RunArchiveUtils.zip(runDir)),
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

    private String defaultEngineName() {
        try {
            return factory().defaultEngine().name();
        } catch (IllegalArgumentException e) {
            // a bad env value must not break the form, execute reports it when the field is left blank
            return TranslateEngine.LLM.name();
        }
    }

    private TranslateEngine translateEngine(Object value) throws ToolException {
        try {
            return value == null || value.toString().isBlank()
                    ? factory().defaultEngine()
                    : TranslateEngine.parse(value.toString());
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
    }

    static LlmSpec claudeSkillSpec(Object value) throws ToolException {
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        var raw = value.toString().strip();
        var prefix = LlmProvider.CLAUDE_CLI.cliName();
        var spec = raw.startsWith(prefix + ":") || raw.startsWith(prefix + "@") ? raw : prefix + ":" + raw;
        try {
            return LlmSpec.parse(spec);
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid Claude skill model: " + e.getMessage(), e);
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
        var files = inputFiles(in.get("file"));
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
        TranslateEngine engine = translateEngine(in.get("translateEngine"));
        var skillSpec = claudeSkillSpec(in.get(CLAUDE_SKILL_MODEL));

        Path data = dataDir(ctx);
        Path jobDir = data.resolve("jobs").resolve(UUID.randomUUID().toString());
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(TcmBookTranslateTool.class.getClassLoader());
        try {
            var inputs = writeInputs(jobDir, files);
            var lookup = factory().lookup();
            var specs = ChatSpecUtils.resolve(llmOverrides(provider, in), lookup);
            var skillModel = skillSpec == null ? null : skillSpec.model();
            var skillEffort = skillSpec == null ? null : skillSpec.effort();
            var service = new TcmBookTranslationService(
                    StepChats.of(specs, lookup),
                    GatePolicy.defaults(),
                    ClaudeEngineSettings.fromEnv(lookup, skillModel, skillEffort));
            var request = new TcmBookTranslationRequest(inputs.getFirst(), target, data.resolve("runs"), steps)
                    .withCache(cache, data.resolve("cache"))
                    .withTranslateEngine(engine);
            boolean zip = !Boolean.FALSE.equals(in.get("zipOutputs"));
            if (inputs.size() > 1) {
                return batchResult(service.runAll(inputs, request), zip);
            }
            var report = service.run(request);
            return successResult(report, resultMessage(report), zip);
        } catch (ToolException e) {
            throw e;
        } catch (QualityGateException e) {
            return failureResult(
                    e.runDir(),
                    "QUALITY GATE FAILED: " + e.getMessage() + (e.report() == null ? "" : "\n\n" + e.report()),
                    e);
        } catch (TcmBookRunException e) {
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

    private TcmLlmClientFactory factory() {
        TcmLlmClientFactory f = factory;
        if (f == null) {
            synchronized (this) {
                f = factory;
                if (f == null) {
                    f = new TcmLlmClientFactory(dataDir(null));
                    factory = f;
                }
            }
        }
        return f;
    }
}
