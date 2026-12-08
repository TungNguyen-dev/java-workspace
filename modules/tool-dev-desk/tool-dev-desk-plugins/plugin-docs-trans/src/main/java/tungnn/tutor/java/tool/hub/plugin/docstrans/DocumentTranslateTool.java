package tungnn.tutor.java.tool.hub.plugin.docstrans;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.pf4j.Extension;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.core.cache.NoOpTranslationCache;
import tungnn.tutor.java.tool.doctrans.core.cache.TranslationCache;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentFormat;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.ClaudeSkillDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.service.TranslationService;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;

@Extension
public class DocumentTranslateTool implements ToolExtension {

    static final int MAX_REPORT_CHARS = 8000;

    private volatile TranslatorFactory factory;

    private static ToolResult toResult(
            ToolContext ctx, Path output, TranslationStats stats, String provider, LanguageCode target, long start)
            throws Exception {
        int ok = stats.translated();
        int failed = stats.failed();
        if (failed > 0 && ok == 0) {
            throw new ToolException(
                    "No segment could be translated (" + failed + " errors). First error: " + stats.firstError());
        }

        StringBuilder msg = new StringBuilder(summary(provider, target, start))
                .append(" — ")
                .append(ok)
                .append(" segments sent to the LLM");

        if (failed > 0) {
            msg.append(", ")
                    .append(failed)
                    .append(" failed segments kept as the original (")
                    .append(stats.firstError())
                    .append(')');
        }
        msg.append(". Duplicate segments and ones found in translation memory are not counted.");

        if (ctx != null && ctx.logger() != null) {
            ctx.logger().info("docs-trans {} → {} ({} ok, {} failed)", output.getFileName(), target, ok, failed);
        }

        return fileResult(output, msg.toString());
    }

    private static ToolResult toSkillResult(
            ToolContext ctx,
            DocumentTranslationResult.Success success,
            String provider,
            LanguageCode target,
            long start)
            throws Exception {
        var output = success.translatedDocument().path();

        if (ctx != null && ctx.logger() != null) {
            ctx.logger().info("docs-trans {} → {} ({})", output.getFileName(), target, success.usage());
        }

        return fileResult(output, skillMessage(summary(provider, target, start), success));
    }

    static String skillMessage(String summary, DocumentTranslationResult.Success success) {
        var notes = success.details().stream()
                .filter(detail -> detail.startsWith(ClaudeSkillDocumentTranslator.USAGE_PREFIX))
                .collect(Collectors.joining(". "));
        var message = summary + ". " + notes + ".";
        var report = success.artifacts()
                .getOrDefault(ClaudeSkillDocumentTranslator.SKILL_REPORT, "")
                // the skill quotes files in the job directory, which is deleted before the user reads this
                .replace(success.translatedDocument().path().getParent() + File.separator, "")
                .strip();
        if (report.isEmpty()) {
            return message;
        }
        if (report.length() > MAX_REPORT_CHARS) {
            report = report.substring(0, MAX_REPORT_CHARS) + "\n... (report truncated)";
        }
        return message + "\n\nSkill report:\n" + report;
    }

    private static String summary(String provider, LanguageCode target, long start) {
        String seconds = String.format(Locale.ROOT, "%.1f", (System.currentTimeMillis() - start) / 1000.0);
        return "Translated to " + target.languageName() + " using " + provider + " in " + seconds + "s";
    }

    private static ToolResult fileResult(Path output, String message) throws Exception {
        String name = output.getFileName().toString();
        return new ToolResult(
                true,
                new ToolFile(name, DocumentFormat.contentTypeOf(name).orElseThrow(), Files.readAllBytes(output)),
                message);
    }

    private static String safeFileName(String filename) {
        if (filename == null || filename.isBlank()) {
            return "document";
        }
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        String name = filename.substring(slash + 1).replaceAll("[<>:\"/\\\\|?\\x00-\\x1F]", "_");
        return name.isBlank() ? "document" : name;
    }

    @Override
    public void init(ToolContext ctx) {
        factory = new TranslatorFactory(TransSupport.dataDir(ctx));
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "docs-trans",
                "Document Translator",
                "Translate Word, Excel, PowerPoint and Markdown documents with an LLM, preserving the formatting",
                "translation",
                ToolLayout.FILE);
    }

    @Override
    public List<ParamSpec> params() {
        return List.of(
                new ParamSpec("file", "file", true, "Document", null, "Supported: .docx, .xlsx, .pptx, .md, .txt"),
                new ParamSpec("targetLang", TransSupport.LANGUAGE_TYPE, true, "Translate to", LanguageCode.VI.name()),
                new ParamSpec(
                        "provider",
                        TranslatorFactory.documentProviderParamType(),
                        true,
                        "LLM provider",
                        factory().defaultDocumentProvider(),
                        TranslatorFactory.DOCUMENT_PROVIDER_HINT),
                new ParamSpec("model", "string", false, "Model", null, TranslatorFactory.MODEL_HINT),
                new ParamSpec(
                        "useMemory",
                        "boolean",
                        false,
                        "Use translation memory",
                        "true",
                        "Reuse earlier translations from the local memory, skipping the LLM call on an exact match."),
                TransSupport.instructionsParam());
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        ToolFile file = (ToolFile) in.get("file");
        if (file == null || file.filename() == null) {
            throw new ToolException("Please provide the file to translate.");
        }

        var format = DocumentFormat.fromFileName(file.filename());
        if (format.isEmpty()) {
            throw new ToolException(
                    "Unsupported file '" + file.filename() + "'. Supported: .docx, .xlsx, .pptx, .md, .txt");
        }

        LanguageCode target = TransSupport.language(in.get("targetLang"));
        String provider = TransSupport.str(in.get("provider"));
        String model = TransSupport.str(in.get("model"));
        boolean dummy = TranslatorFactory.DUMMY.equalsIgnoreCase(provider);
        var options = dummy ? TranslationOptions.NONE : TransSupport.options(in.get("instructions"));
        boolean useMemory = Boolean.TRUE.equals(in.get("useMemory")) && !dummy;

        Path jobDir = TransSupport.dataDir(ctx)
                .resolve("jobs")
                .resolve(UUID.randomUUID().toString());
        long start = System.currentTimeMillis();

        try {
            return TransSupport.withPluginClassLoader(() -> {
                var skillTranslator = factory().documentTranslator(provider, model, format.get());
                TranslationService service = skillTranslator.isPresent()
                        ? TranslationService.withoutTextTranslator()
                        : TranslationService.create(
                                factory().create(provider, model),
                                useMemory ? TransSupport.memory(ctx) : NoOpTranslationCache.INSTANCE,
                                factory().batchOverride());

                Files.createDirectories(jobDir);
                Path input = jobDir.resolve(safeFileName(file.filename()));
                Files.write(input, Objects.requireNonNull(file.content(), "File content cannot be null"));

                DocumentTranslationResult result = skillTranslator.isPresent()
                        ? service.translateDocument(
                                skillTranslator.get(),
                                new DocumentTranslationRequest.Single(
                                        new DocumentTranslationRequest.DocumentSource(input), target, options, null))
                        : service.translateDocument(input, target, options);
                var toolResult = switch (result) {
                    case DocumentTranslationResult.Failure f ->
                        throw new ToolException(
                                "Translation failed: " + f.error().message());
                    case DocumentTranslationResult.Success s ->
                        skillTranslator.isPresent()
                                ? toSkillResult(ctx, s, provider, target, start)
                                : toResult(ctx, s.translatedDocument().path(), s.stats(), provider, target, start);
                };
                return options.instructions().isEmpty()
                        ? toolResult
                        : new ToolResult(
                                toolResult.success(),
                                toolResult.data(),
                                TransSupport.INSTRUCTIONS_NOTE + ". " + toolResult.message());
            });
        } finally {
            TransSupport.deleteRecursively(jobDir);
        }
    }

    private TranslatorFactory factory() {
        TranslatorFactory f = factory;
        if (f == null) {
            synchronized (this) {
                f = factory;
                if (f == null) {
                    f = new TranslatorFactory(TransSupport.dataDir(null));
                    factory = f;
                }
            }
        }
        return f;
    }
}
