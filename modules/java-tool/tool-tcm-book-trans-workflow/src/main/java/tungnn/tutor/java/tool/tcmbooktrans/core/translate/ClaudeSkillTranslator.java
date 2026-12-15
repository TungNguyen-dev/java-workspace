package tungnn.tutor.java.tool.tcmbooktrans.core.translate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.chat.cache.CacheKeyUtils;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.ClaudeSkillDocumentTranslator;
import tungnn.tutor.java.tool.doctrans.core.translator.document.impl.ClaudeSkillDocumentTranslator.SkillRunner;

public final class ClaudeSkillTranslator implements TcmBookTranslator {

    public static final String SKILL_ENV = "MEDDOC_CLAUDE_SKILL";
    public static final String SKILL_FILE_ENV = "MEDDOC_CLAUDE_SKILL_FILE";
    public static final String TIMEOUT_SECONDS_ENV = "MEDDOC_CLAUDE_SKILL_TIMEOUT_SECONDS";
    public static final String MAX_TURNS_ENV = "MEDDOC_CLAUDE_SKILL_MAX_TURNS";
    public static final String DEFAULT_SKILL = "dich-giao-trinh-markdown";
    static final String SOURCE_FILE = "source.md";
    private static final String ENV_PREFIX = "MEDDOC_CLAUDE_SKILL";
    private final ClaudeSkillDocumentTranslator delegate;
    private final String modelKey;

    public ClaudeSkillTranslator(SkillRunner runner, String skill, String instructions, String modelKey) {
        this(
                new ClaudeSkillDocumentTranslator(
                        runner, skill, instructions, "set " + SKILL_ENV + " or " + SKILL_FILE_ENV),
                modelKey);
    }

    private ClaudeSkillTranslator(ClaudeSkillDocumentTranslator delegate, String modelKey) {
        this.delegate = delegate;
        this.modelKey = Objects.requireNonNull(modelKey, "modelKey must not be null");
    }

    public static ClaudeSkillTranslator fromEnv(UnaryOperator<String> env) {
        return fromEnv(env, null, null);
    }

    public static ClaudeSkillTranslator fromEnv(UnaryOperator<String> env, String model, String effort) {
        // the model and effort come from the spec, the old MEDDOC_CLAUDE_SKILL_MODEL and _EFFORT are ignored
        UnaryOperator<String> specOnly = name ->
                (ENV_PREFIX + "_MODEL").equals(name) || (ENV_PREFIX + "_EFFORT").equals(name) ? null : env.apply(name);
        var options = ClaudeSkillDocumentTranslator.options(specOnly, ENV_PREFIX, model, effort);
        return new ClaudeSkillTranslator(
                ClaudeSkillDocumentTranslator.create(env, ENV_PREFIX, SKILL_ENV, DEFAULT_SKILL, options),
                "claude-skill|" + options.model() + ":" + options.effort());
    }

    public static String usageOf(ClaudeCliResult cli) {
        return ClaudeSkillDocumentTranslator.usageOf(cli);
    }

    @Override
    public MarkdownDocument readTranslation(Path translated) throws IOException {
        return SourceMarkdownUtils.toMarkdown(translated);
    }

    @Override
    public boolean keepsWorkFiles() {
        return true;
    }

    @Override
    public Optional<String> modelKey() {
        return Optional.of(modelKey);
    }

    @Override
    public String description() {
        return " with the Claude CLI skill";
    }

    @Override
    public List<String> runDetailPrefixes() {
        return List.of(ClaudeSkillDocumentTranslator.USAGE_PREFIX, ClaudeSkillDocumentTranslator.REPORT_PREFIX);
    }

    @Override
    public String cacheKey(LanguageCode target, Glossary glossary, MarkdownDocument chineseSource) {
        return cacheKey(target, chineseSource);
    }

    public String fingerprint() {
        return delegate.fingerprint();
    }

    public String cacheKey(LanguageCode target, MarkdownDocument chineseSource) {
        return CacheKeyUtils.sha256(
                fingerprint(), target.name(), chineseSource == null ? null : chineseSource.toMarkdown());
    }

    @Override
    public DocumentTranslationResult translate(DocumentTranslationRequest.Single request) {
        return delegate.translate(request);
    }

    public MarkdownTranslation translate(MarkdownDocument source, LanguageCode target, Path workDir)
            throws IOException {
        var directory = Files.createDirectories(workDir.toAbsolutePath());
        var input = directory.resolve(SOURCE_FILE);
        MarkdownDocumentUtils.writeDocument(source, input);
        var run = delegate.run(input, target, directory);
        return new MarkdownTranslation(
                SourceMarkdownUtils.toMarkdown(run.output()),
                TranslationStats.NONE,
                List.of(),
                run.details(),
                run.artifacts(),
                run.usage());
    }
}
