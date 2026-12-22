package tungnn.tutor.java.tool.doctrans.tcm.core.translate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.advisor.cache.CacheKeyUtils;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.ai.skill.LlmSkillResult;
import tungnn.tutor.java.ai.skill.LlmSkillUtils;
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

public final class ClaudeSkillTranslator implements TcmTranslator {

    public static final String SKILL_ENV = "TCM_CLAUDE_SKILL";
    public static final String SKILL_FILE_ENV = "TCM_CLAUDE_SKILL_FILE";
    public static final String TIMEOUT_SECONDS_ENV = "TCM_CLAUDE_SKILL_TIMEOUT_SECONDS";
    public static final String MAX_TURNS_ENV = "TCM_CLAUDE_SKILL_MAX_TURNS";
    public static final String DEFAULT_SKILL = "dich-sach-dong-y";
    static final String SOURCE_FILE = "source.md";
    private static final String ENV_PREFIX = "TCM_CLAUDE_SKILL";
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

    public static ClaudeSkillTranslator fromEnv(UnaryOperator<String> env, LlmModel model, LlmEffort effort) {
        return fromEnv(env, model, effort, null);
    }

    public static ClaudeSkillTranslator fromEnv(
            UnaryOperator<String> env, LlmModel model, LlmEffort effort, String skill) {
        if (model == null) {
            throw new IllegalArgumentException("claude-skill needs a model, one of " + LlmModel.keys());
        }
        var settings = new LlmSettings(LlmProvider.CLAUDE_SKILL, model, effort, null);
        var client = LlmSkillUtils.create(settings, env, ENV_PREFIX);
        return new ClaudeSkillTranslator(
                ClaudeSkillDocumentTranslator.create(env, ENV_PREFIX, SKILL_ENV, DEFAULT_SKILL, skill, client),
                "claude-skill|" + (skill == null ? "" : skill + "|") + client.model() + ":" + client.effort());
    }

    public static String usageOf(LlmSkillResult result) {
        return ClaudeSkillDocumentTranslator.usageOf(result);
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
        var source = chineseSource == null ? null : chineseSource.toMarkdown();
        // without a glossary the key stays what it was before the skill received one
        return glossary == null
                ? CacheKeyUtils.sha256(fingerprint(), target.name(), source)
                : CacheKeyUtils.sha256(fingerprint(), target.name(), String.valueOf(glossary), source);
    }

    public String fingerprint() {
        return delegate.fingerprint();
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
