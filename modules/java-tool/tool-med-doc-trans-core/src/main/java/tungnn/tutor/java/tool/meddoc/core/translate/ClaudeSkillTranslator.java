package tungnn.tutor.java.tool.meddoc.core.translate;

import java.nio.file.StandardCopyOption;
import java.time.Instant;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationErrorCode;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.cache.CacheKeyUtils;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;

public final class ClaudeSkillTranslator implements MedDocTranslator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeSkillTranslator.class);
    public static final String SKILL_ENV = "MEDDOC_CLAUDE_SKILL";
    public static final String SKILL_FILE_ENV = "MEDDOC_CLAUDE_SKILL_FILE";
    public static final String TIMEOUT_SECONDS_ENV = "MEDDOC_CLAUDE_SKILL_TIMEOUT_SECONDS";
    public static final String MAX_TURNS_ENV = "MEDDOC_CLAUDE_SKILL_MAX_TURNS";
    public static final String MODEL_ENV = "MEDDOC_CLAUDE_SKILL_MODEL";
    public static final String EFFORT_ENV = "MEDDOC_CLAUDE_SKILL_EFFORT";
    public static final String DEFAULT_SKILL = "dich-giao-trinh-markdown";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(60);

    static final String SOURCE_FILE = "source.md";
    static final String OUTPUT_FILE = "translated.md";
    private static final String SKILL_OUTPUT_GLOB = "*_ban_dich_*.md";
    private static final int MAX_ANSWER_CHARS = 500;
    private static final String SKILL_REPORT = "claude_skill_report.md";
    private static final String USAGE_PREFIX = "Claude CLI: ";
    private static final String REPORT_PREFIX = "Skill report: ";

    private static final String SLASH_COMMAND = "/%s %s";
    private static final String FILE_COMMAND = "Translate the file %s by following the skill in the system prompt.";
    private static final String TASK = """
        Target language: %s.
        Write the translated Markdown to %s.
        This run is unattended: do not use SendUserFile and do not ask questions.
        Run every python3 command on its own: no other command before it, no ';', '&&' or pipes.\
        """;

    private record SkillRun(Path output, List<String> details, Map<String, String> artifacts, String usage) {}

    @FunctionalInterface
    public interface SkillRunner {
        ClaudeCliResult run(String prompt, String appendSystemPrompt, Path workDir);
    }

    private final SkillRunner runner;
    private final String skill;
    private final String instructions;
    private final String modelKey;

    public ClaudeSkillTranslator(SkillRunner runner, String skill, String instructions, String modelKey) {
        this.runner = Objects.requireNonNull(runner, "runner must not be null");
        this.skill = Objects.requireNonNull(skill, "skill must not be null");
        this.instructions = instructions;
        this.modelKey = Objects.requireNonNull(modelKey, "modelKey must not be null");
    }

    public static ClaudeSkillTranslator fromEnv(UnaryOperator<String> env) {
        return fromEnv(env, null, null);
    }

    public static ClaudeSkillTranslator fromEnv(UnaryOperator<String> env, String model, String effort) {
        LlmSpec.checkEffort(EFFORT_ENV, env.apply(EFFORT_ENV));
        LlmSpec.checkEffort("effort", effort);
        var options = ClaudeCliOptions.fromEnv(
                        name -> ClaudeCliOptions.MAX_TURNS_ENV.equals(name) ? null : env.apply(name))
                .withModel(env.apply(MODEL_ENV))
                .withEffort(env.apply(EFFORT_ENV))
                .withModel(model)
                .withEffort(effort)
                .withTimeout(timeout(env))
                .withMaxTurns(ClaudeCliOptions.parseMaxTurns(MAX_TURNS_ENV, env.apply(MAX_TURNS_ENV)));
        var skill = env.apply(SKILL_ENV);
        var skillFile = env.apply(SKILL_FILE_ENV);
        return new ClaudeSkillTranslator(
                (prompt, system, workDir) -> ClaudeCliUtils.runSkill(prompt, system, workDir, options),
                skill == null || skill.isBlank() ? DEFAULT_SKILL : skill.strip().replaceFirst("^/", ""),
                skillFile == null || skillFile.isBlank() ? null : read(Path.of(skillFile.strip())),
                "claude-skill|" + options.model() + "@" + options.effort());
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
        return List.of(USAGE_PREFIX, REPORT_PREFIX);
    }

    @Override
    public String cacheKey(LanguageCode target, Glossary glossary, MarkdownDocument chineseSource) {
        return cacheKey(target, chineseSource);
    }

    public static String usageOf(ClaudeCliResult cli) {
        var cost = cli.costUsd() == null ? "unknown" : String.format(Locale.ROOT, "$%.4f", cli.costUsd());
        return "cost %s, in %d / out %d tokens"
                .formatted(
                        cost,
                        cli.inputTokens() + cli.cacheReadTokens() + cli.cacheCreationTokens(),
                        cli.outputTokens());
    }

    public String fingerprint() {
        return String.join("\n", SLASH_COMMAND, FILE_COMMAND, TASK, skill, String.valueOf(instructions));
    }

    public String cacheKey(LanguageCode target, MarkdownDocument chineseSource) {
        return CacheKeyUtils.sha256(
                fingerprint(), target.name(), chineseSource == null ? null : chineseSource.toMarkdown());
    }

    @Override
    public DocumentTranslationResult translate(DocumentTranslationRequest.Single request) {
        try {
            var input = request.documentSource().path().toAbsolutePath();
            var run = runSkill(input, request.targetLanguage(), input.getParent());
            var output = request.resolveOutputPath(Instant.now()).toAbsolutePath();
            // copied as is: parsing and writing it again could change what the skill produced
            if (!output.equals(run.output())) {
                Files.copy(run.output(), output, StandardCopyOption.REPLACE_EXISTING);
            }
            return new DocumentTranslationResult.Success(
                    new DocumentTranslationResult.TranslatedDocument(output),
                    TranslationStats.NONE,
                    run.details(),
                    run.artifacts(),
                    run.usage());
        } catch (Exception e) {
            return new DocumentTranslationResult.Failure(
                    TranslationError.of(TranslationErrorCode.TRANSLATION_FAILED, e.getMessage()), e);
        }
    }

    public MarkdownTranslation translate(MarkdownDocument source, LanguageCode target, Path workDir)
            throws IOException {
        var directory = Files.createDirectories(workDir.toAbsolutePath());
        var input = directory.resolve(SOURCE_FILE);
        MarkdownDocumentUtils.writeDocument(source, input);
        var run = runSkill(input, target, directory);
        return new MarkdownTranslation(
                SourceMarkdownUtils.toMarkdown(run.output()),
                TranslationStats.NONE,
                List.of(),
                run.details(),
                run.artifacts(),
                run.usage());
    }

    private SkillRun runSkill(Path input, LanguageCode target, Path directory) throws IOException {
        var command = instructions == null ? SLASH_COMMAND.formatted(skill, input) : FILE_COMMAND.formatted(input);
        var prompt = command + "\n" + TASK.formatted(target.languageName(), directory.resolve(OUTPUT_FILE));
        var cli = runner.run(prompt, instructions, directory);
        var output = findOutput(directory, cli);
        var usage = usageOf(cli);
        var details = new ArrayList<String>();
        details.add(USAGE_PREFIX + usage);
        details.add(REPORT_PREFIX + SKILL_REPORT);
        var denials = cli.permissionDenials();
        if (denials > 0) {
            LOGGER.warn("The Claude CLI denied {} tool calls", denials);
            details.add(USAGE_PREFIX + denials + " tool calls were denied, check the translation for gaps");
        }
        return new SkillRun(output, details, Map.of(SKILL_REPORT, cli.text()), usage);
    }

    private static Path findOutput(Path directory, ClaudeCliResult cli) throws IOException {
        var candidates = new ArrayList<Path>();
        candidates.add(directory.resolve(OUTPUT_FILE));
        // the skill names its own output file, and the model may follow it instead of the prompt
        try (var files = Files.newDirectoryStream(directory, SKILL_OUTPUT_GLOB)) {
            files.forEach(candidates::add);
        }
        for (var candidate : candidates) {
            if (Files.isRegularFile(candidate)
                    && !Files.readString(candidate, StandardCharsets.UTF_8).isBlank()) {
                return candidate;
            }
        }
        var answer = cli.text().strip();
        throw new IOException("The Claude skill wrote no translation to " + directory.resolve(OUTPUT_FILE)
                + ". Check that the skill is installed (set " + SKILL_ENV + " or " + SKILL_FILE_ENV
                + "). Claude answered: "
                + (answer.length() <= MAX_ANSWER_CHARS ? answer : answer.substring(0, MAX_ANSWER_CHARS) + "..."));
    }

    private static Duration timeout(UnaryOperator<String> env) {
        var raw = env.apply(TIMEOUT_SECONDS_ENV);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_TIMEOUT;
        }
        try {
            return Duration.ofSeconds(Long.parseLong(raw.strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid value for " + TIMEOUT_SECONDS_ENV + ": '" + raw + "'", e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read the skill file " + file + " from " + SKILL_FILE_ENV, e);
        }
    }
}
