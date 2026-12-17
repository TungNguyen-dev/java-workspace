package tungnn.tutor.java.tool.hub.plugin.textcorrection;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.pf4j.Extension;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.ai.chat.cache.CachingTextChat;
import tungnn.tutor.java.ai.chat.cache.FileChatCache;
import tungnn.tutor.java.ai.config.LlmEnvConfig;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.textcorrection.CorrectionProfile;
import tungnn.tutor.java.tool.textcorrection.CorrectionReportUtils;
import tungnn.tutor.java.tool.textcorrection.MarkdownTextCorrector;
import tungnn.tutor.java.tool.textcorrection.SourceCorrection;

@Extension
public class TextCorrectionTool implements ToolExtension {

    private static final String ENV_DEFAULT_MODEL = "DEV_DESK_DEFAULT_MODEL";
    private static final List<String> IGNORED_ENV = List.of("DOCTRANS_TRANSLATOR_MODEL", "DOCTRANS_TRANSLATOR_PROVIDER");
    private static final String MARKDOWN_TYPE = "text/markdown";
    private static final List<String> SUPPORTED = List.of(".md", ".markdown", ".txt");

    private final BiFunction<LlmSpec, UnaryOperator<String>, ConfiguredChat> chatFactory;
    private volatile LlmEnvConfig config;

    public TextCorrectionTool() {
        this(LlmChatUtils::create);
    }

    TextCorrectionTool(BiFunction<LlmSpec, UnaryOperator<String>, ConfiguredChat> chatFactory) {
        this.chatFactory = chatFactory;
    }

    @Override
    public void init(ToolContext ctx) {
        if (ctx != null && ctx.dataDir() != null) {
            var dir = ctx.dataDir().toAbsolutePath();
            // The parent is the hub data root, so one llm.properties there serves every plugin
            config = LlmEnvConfig.of(dir, dir.getParent());
        }
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "text-correct",
                "Spelling and OCR Corrector",
                "Fix spelling and OCR errors in the headings and paragraphs of a Markdown or text document with an LLM",
                "document",
                ToolLayout.FILE);
    }

    @Override
    public List<ParamSpec> params() {
        var profiles = Arrays.stream(CorrectionProfile.values()).map(Enum::name).collect(Collectors.joining("|"));
        return List.of(
                new ParamSpec("file", "file", true, "Document", null, "Supported: .md, .markdown, .txt"),
                new ParamSpec(
                        "profile",
                        "enum:" + profiles,
                        true,
                        "Correction profile",
                        CorrectionProfile.ZH_OCR.name(),
                        "ZH_OCR: Chinese medical text from OCR. VI_SPELLING, EN_SPELLING: spelling check."),
                new ParamSpec(
                        "model",
                        "string",
                        true,
                        "LLM model",
                        defaultModel(),
                        "Format: provider:model[@effort], the model is required, e.g. deepseek:deepseek-flash |"
                                + " claude:opus-5.5@high. The effort (low, medium, high, xhigh, max) is only for"
                                + " claude.\nDefault of this field: DEV_DESK_DEFAULT_MODEL.\n"
                                + config().configHint()),
                new ParamSpec(
                        "cache",
                        "enum:ON|OFF|REFRESH",
                        false,
                        "Cache",
                        CacheMode.ON.name(),
                        "ON reuses earlier LLM answers. REFRESH asks the LLM again and stores the new answers.",
                        ParamSpec.ADVANCED),
                new ParamSpec(
                        "includeReport",
                        "boolean",
                        false,
                        "Include report",
                        "false",
                        "Return a zip with the corrected document and the list of corrections"));
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        if (!(in.get("file") instanceof ToolFile file) || file.filename() == null) {
            throw new ToolException("Please provide the document to correct.");
        }
        var lowerName = file.filename().toLowerCase(Locale.ROOT);
        if (SUPPORTED.stream().noneMatch(lowerName::endsWith)) {
            throw new ToolException("Unsupported file '" + file.filename() + "'. Supported: .md, .markdown, .txt");
        }
        var profile = profileOf(in.get("profile"));
        var spec = specOf(in);
        var cacheMode = cacheModeOf(in.get("cache"));
        return PluginClassLoaderUtils.withPluginClassLoader(TextCorrectionTool.class, () -> {
            var configured = createChat(spec);
            var concurrency = configured.maxConcurrency() == null
                    ? MarkdownTextCorrector.DEFAULT_CONCURRENCY
                    : configured.maxConcurrency();
            var chat = cached(ctx, configured, spec, config().lookup(), profile, cacheMode);
            var correction = new MarkdownTextCorrector(chat, profile, concurrency)
                    .correctSource(new String(file.content(), StandardCharsets.UTF_8));
            var result = correction.result();
            if (result.checkedTexts() > 0 && result.failedTexts() == result.checkedTexts()) {
                throw new ToolException("Every LLM call failed: " + result.firstError());
            }
            return toResult(file.filename(), correction, Boolean.TRUE.equals(in.get("includeReport")));
        });
    }

    private ConfiguredChat createChat(LlmSpec spec) throws ToolException {
        try {
            return chatFactory.apply(spec, config().lookup());
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new ToolException(
                    "Incomplete LLM configuration: " + e.getMessage() + ". " + config().configHint(), e);
        }
    }

    private static TextChat cached(
            ToolContext ctx,
            ConfiguredChat configured,
            LlmSpec spec,
            UnaryOperator<String> env,
            CorrectionProfile profile,
            CacheMode mode) {
        if (ctx == null || ctx.dataDir() == null || mode == CacheMode.OFF || configured.label() == null) {
            return configured.chat();
        }
        return new CachingTextChat(
                configured.chat(),
                new FileChatCache(ctx.dataDir().resolve("cache")),
                mode,
                "text-correct/" + profile.name(),
                spec + "|" + configured.label() + "|" + LlmChatUtils.endpointOf(spec, env));
    }

    private static CacheMode cacheModeOf(Object value) throws ToolException {
        if (value == null || value.toString().isBlank()) {
            return CacheMode.ON;
        }
        try {
            return CacheMode.parse(value.toString());
        } catch (IllegalArgumentException e) {
            throw new ToolException(e.getMessage(), e);
        }
    }

    private LlmSpec specOf(Map<String, Object> in) throws ToolException {
        var model = requiredModel(in.get("model"));
        try {
            return LlmSpec.parse(model);
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid LLM: " + e.getMessage(), e);
        }
    }

    private static CorrectionProfile profileOf(Object value) throws ToolException {
        if (value == null) {
            return CorrectionProfile.ZH_OCR;
        }
        try {
            return CorrectionProfile.valueOf(value.toString().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ToolException("Unsupported profile: " + value, e);
        }
    }

    private static ToolResult toResult(String filename, SourceCorrection correction, boolean includeReport)
            throws IOException {
        var result = correction.result();
        var baseName = baseName(filename);
        var correctedName = baseName + ".corrected.md";
        var corrected = correction.markdown().getBytes(StandardCharsets.UTF_8);
        var message = "Checked %d texts, changed %d blocks"
                .formatted(result.checkedTexts(), result.fixes().size());
        if (result.failedTexts() > 0) {
            message += ". WARNING: %d texts were kept unchanged because the LLM call failed: %s"
                    .formatted(result.failedTexts(), result.firstError());
        }
        if (!includeReport) {
            return new ToolResult(true, new ToolFile(correctedName, MARKDOWN_TYPE, corrected), message);
        }
        var entries = new LinkedHashMap<String, byte[]>();
        entries.put(correctedName, corrected);
        entries.put(
                "corrections.md", CorrectionReportUtils.render(result.fixes()).getBytes(StandardCharsets.UTF_8));
        return new ToolResult(
                true, new ToolFile(baseName + "-corrected.zip", "application/zip", zip(entries)), message);
    }

    private static String baseName(String filename) {
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        var name = filename.substring(slash + 1).replaceAll("[<>:\"/\\\\|?*\\x00-\\x1F]", "_");
        int dot = name.lastIndexOf('.');
        var base = dot > 0 ? name.substring(0, dot) : name;
        return base.isBlank() ? "document" : base;
    }

    private static byte[] zip(Map<String, byte[]> entries) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            for (var entry : entries.entrySet()) {
                out.putNextEntry(new ZipEntry(entry.getKey()));
                out.write(entry.getValue());
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    private String defaultModel() {
        return config().defaultSpec(ENV_DEFAULT_MODEL, IGNORED_ENV, spec -> LlmSpec.parse(spec) != null);
    }

    private String requiredModel(Object requested) throws ToolException {
        var model = requested == null || requested.toString().isBlank()
                ? defaultModel()
                : requested.toString().strip();
        if (model == null) {
            throw new ToolException("Choose an LLM model as provider:model[@effort], or set " + ENV_DEFAULT_MODEL + ". "
                    + config().configHint());
        }
        return model;
    }

    private LlmEnvConfig config() {
        var current = config;
        if (current == null) {
            current = LlmEnvConfig.of(Path.of(System.getProperty("java.io.tmpdir"), "text-correction"));
            config = current;
        }
        return current;
    }
}
