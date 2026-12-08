package tungnn.tutor.java.tool.meddoc.core.translate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Objects;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.chat.cache.CacheKeyUtils;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.MarkdownDocumentUtils;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.infra.document.converter.SourceMarkdownUtils;
import tungnn.tutor.java.tool.doctrans.core.text.LanguageCode;

public final class ClaudeSkillTranslator {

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

    private static final String SLASH_COMMAND = "/%s %s";
    private static final String FILE_COMMAND = "Translate the file %s by following the skill in the system prompt.";
    private static final String TASK = """
        Target language: %s.
        Write the translated Markdown to %s.
        This run is unattended: do not use SendUserFile and do not ask questions.
        Run every python3 command on its own: no other command before it, no ';', '&&' or pipes.\
        """;

    @FunctionalInterface
    public interface SkillRunner {
        ClaudeCliResult run(String prompt, String appendSystemPrompt, Path workDir);
    }

    public record Translation(MarkdownDocument document, ClaudeCliResult cli) {}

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

    public String modelKey() {
        return modelKey;
    }

    public String fingerprint() {
        return String.join("\n", SLASH_COMMAND, FILE_COMMAND, TASK, skill, String.valueOf(instructions));
    }

    public String cacheKey(LanguageCode target, MarkdownDocument chineseSource) {
        return CacheKeyUtils.sha256(
                fingerprint(), target.name(), chineseSource == null ? null : chineseSource.toMarkdown());
    }

    public Translation translate(MarkdownDocument source, LanguageCode target, Path workDir) throws IOException {
        var directory = Files.createDirectories(workDir.toAbsolutePath());
        var input = directory.resolve(SOURCE_FILE);
        MarkdownDocumentUtils.writeDocument(source, input);
        var command = instructions == null ? SLASH_COMMAND.formatted(skill, input) : FILE_COMMAND.formatted(input);
        var prompt = command + "\n" + TASK.formatted(target.languageName(), directory.resolve(OUTPUT_FILE));
        var cli = runner.run(prompt, instructions, directory);
        var output = findOutput(directory, cli);
        return new Translation(SourceMarkdownUtils.toMarkdown(output), cli);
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
