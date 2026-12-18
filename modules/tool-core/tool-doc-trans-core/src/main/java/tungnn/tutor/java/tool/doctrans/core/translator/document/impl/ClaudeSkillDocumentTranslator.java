package tungnn.tutor.java.tool.doctrans.core.translator.document.impl;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.config.LlmChoice;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliSkill;
import tungnn.tutor.java.claude.cli.ClaudeCliSkillRequest;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationError;
import tungnn.tutor.java.tool.doctrans.core.TranslationErrorCode;
import tungnn.tutor.java.tool.doctrans.core.TranslationOptions;
import tungnn.tutor.java.tool.doctrans.core.TranslationStats;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentFormat;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationRequest;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslationResult;
import tungnn.tutor.java.tool.doctrans.core.translator.document.DocumentTranslator;

public final class ClaudeSkillDocumentTranslator implements DocumentTranslator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClaudeSkillDocumentTranslator.class);

    public static final String USAGE_PREFIX = "Claude CLI: ";
    public static final String REPORT_PREFIX = "Skill report: ";
    public static final String SKILL_REPORT = "claude_skill_report.md";

    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(60);
    private static final int MAX_ANSWER_CHARS = 500;
    private static final String OUTPUT_NAME = "translated.";
    private static final String SKILL_OUTPUT_GLOB = "*_ban_dich_*.";
    private static final String MARKDOWN_EXTENSIONS = "{md,markdown,txt}";

    private static final String FILE_COMMAND = "Translate the file %s by following the skill in the system prompt.";
    private static final String TASK = """
        Target language: %s.
        Write the translated Markdown to %s.
        This run is unattended: do not use SendUserFile and do not ask questions.
        Run every python3 command on its own: no other command before it, no ';', '&&' or pipes.\
        """;
    private static final String DOCUMENT_TASK = TASK.replace("translated Markdown", "translated document");

    @FunctionalInterface
    public interface SkillRunner {
        ClaudeCliResult run(String skillName, String prompt, String appendSystemPrompt, Path workDir);
    }

    public record SkillRun(Path output, List<String> details, Map<String, String> artifacts, String usage) {}

    private final SkillRunner runner;
    private final String skill;
    private final String instructions;
    private final String setupHint;

    public ClaudeSkillDocumentTranslator(SkillRunner runner, String skill, String instructions, String setupHint) {
        this.runner = Objects.requireNonNull(runner, "runner must not be null");
        this.skill = Objects.requireNonNull(skill, "skill must not be null");
        try {
            ClaudeCliSkill.name(skill);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(e.getMessage() + " (" + setupHint + ")", e);
        }
        this.instructions = instructions;
        this.setupHint = Objects.requireNonNull(setupHint, "setupHint must not be null");
    }

    public static ClaudeCliOptions options(UnaryOperator<String> env, String prefix, String model, String effort) {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("claude-skill needs a model: " + LlmChoice.SYNTAX);
        }
        var effortEnv = prefix + "_EFFORT";
        LlmSpec.checkEffort(effortEnv, env.apply(effortEnv));
        LlmSpec.checkEffort("effort", effort);
        var maxTurnsEnv = prefix + "_MAX_TURNS";
        // the generic turn limit is meant for single answers and would cut a skill run short
        return ClaudeCliOptions.fromEnv(
                        name -> ClaudeCliOptions.MAX_TURNS_ENV.equals(name) ? null : env.apply(name), model)
                .withEffort(env.apply(effortEnv))
                .withEffort(effort)
                .withTimeout(timeout(env, prefix + "_TIMEOUT_SECONDS"))
                .withMaxTurns(ClaudeCliOptions.parseMaxTurns(maxTurnsEnv, env.apply(maxTurnsEnv)));
    }

    public static ClaudeSkillDocumentTranslator create(
            UnaryOperator<String> env, String prefix, String skillEnv, String defaultSkill, ClaudeCliOptions options) {
        return create(env, prefix, skillEnv, defaultSkill, null, options);
    }

    public static ClaudeSkillDocumentTranslator create(
            UnaryOperator<String> env,
            String prefix,
            String skillEnv,
            String defaultSkill,
            String skillOverride,
            ClaudeCliOptions options) {
        var skill = skillOverride != null && !skillOverride.isBlank() ? skillOverride : env.apply(skillEnv);
        var skillFileEnv = prefix + "_FILE";
        var skillFile = env.apply(skillFileEnv);
        return new ClaudeSkillDocumentTranslator(
                (skillName, prompt, system, workDir) ->
                        ClaudeCliSkill.run(ClaudeCliSkillRequest.of(skillName, prompt, system, workDir), options),
                skill == null || skill.isBlank() ? defaultSkill : skill.strip().replaceFirst("^/", ""),
                skillFile == null || skillFile.isBlank() ? null : read(Path.of(skillFile.strip()), skillFileEnv),
                "set " + skillEnv + " or " + skillFileEnv);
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
        return String.join(
                "\n", ClaudeCliSkill.COMMAND_FORMAT, FILE_COMMAND, TASK, skill, String.valueOf(instructions));
    }

    @Override
    public DocumentTranslationResult translate(DocumentTranslationRequest.Single request) {
        try {
            var input = request.documentSource().path().toAbsolutePath();
            var run = run(
                    input,
                    request.targetLanguage(),
                    input.getParent(),
                    request.translationOptions(),
                    request.translationGlossary());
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

    public SkillRun run(Path input, LanguageCode target, Path directory) throws IOException {
        return run(input, target, directory, TranslationOptions.NONE);
    }

    public SkillRun run(Path input, LanguageCode target, Path directory, TranslationOptions options)
            throws IOException {
        return run(input, target, directory, options, null);
    }

    public SkillRun run(Path input, LanguageCode target, Path directory, TranslationOptions options, Glossary glossary)
            throws IOException {
        var extension = extensionOf(input);
        var markdown = DocumentFormat.fromExtension(extension)
                .filter(DocumentFormat.MARKDOWN::equals)
                .isPresent();
        var expected = directory.resolve(OUTPUT_NAME + extension);
        var skillName = instructions == null ? skill : null;
        var command = instructions == null ? input.toString() : FILE_COMMAND.formatted(input);
        var task = (markdown ? TASK : DOCUMENT_TASK).formatted(target.languageName(), expected);
        var cli = runner.run(
                skillName,
                command + "\n" + task,
                systemPrompt(options, glossarySection(input, markdown, glossary)),
                directory);
        var output = findOutput(input, expected, markdown ? MARKDOWN_EXTENSIONS : extension, cli);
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

    private static String glossarySection(Path input, boolean markdown, Glossary glossary) throws IOException {
        // office documents are binary, so their text cannot be matched against the glossary here
        if (glossary == null || !markdown) {
            return "";
        }
        return glossary.promptSectionFor(Files.readString(input, StandardCharsets.UTF_8))
                .strip();
    }

    private String systemPrompt(TranslationOptions options, String glossarySection) {
        var optionsText = options == null ? "" : options.text();
        var extra = glossarySection.isEmpty()
                ? optionsText
                : optionsText.isEmpty() ? glossarySection : optionsText + "\n\n" + glossarySection;
        if (extra.isEmpty()) {
            return instructions;
        }
        return instructions == null ? extra : instructions + "\n\n" + extra;
    }

    private Path findOutput(Path input, Path expected, String extensions, ClaudeCliResult cli) throws IOException {
        var candidates = new ArrayList<Path>();
        candidates.add(expected);
        // the skill names its own output file, and the model may follow it instead of the prompt
        try (var files = Files.newDirectoryStream(expected.getParent(), SKILL_OUTPUT_GLOB + extensions)) {
            files.forEach(candidates::add);
        }
        for (var candidate : candidates) {
            if (!candidate.equals(input) && Files.isRegularFile(candidate) && hasContent(candidate)) {
                return candidate;
            }
        }
        var answer = cli.text().strip();
        throw new IOException("The Claude skill wrote no translation to " + expected
                + ". Check that the skill is installed (" + setupHint + "). Claude answered: "
                + (answer.length() <= MAX_ANSWER_CHARS ? answer : answer.substring(0, MAX_ANSWER_CHARS) + "..."));
    }

    private static boolean hasContent(Path file) throws IOException {
        // office documents are binary, so only text outputs can be checked for being blank
        if (DocumentFormat.fromFileName(file.getFileName().toString()).orElse(null) != DocumentFormat.MARKDOWN) {
            return Files.size(file) > 0;
        }
        return !Files.readString(file, StandardCharsets.UTF_8).isBlank();
    }

    private static String extensionOf(Path file) {
        var name = file.getFileName().toString();
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private static Duration timeout(UnaryOperator<String> env, String name) {
        var raw = env.apply(name);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_TIMEOUT;
        }
        try {
            return Duration.ofSeconds(Long.parseLong(raw.strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid value for " + name + ": '" + raw + "'", e);
        }
    }

    private static String read(Path file, String envName) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read the skill file " + file + " from " + envName, e);
        }
    }
}
