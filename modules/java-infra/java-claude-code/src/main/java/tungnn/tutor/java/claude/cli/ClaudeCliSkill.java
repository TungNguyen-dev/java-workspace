package tungnn.tutor.java.claude.cli;

import java.util.Objects;

public final class ClaudeCliSkill {
    public static final String COMMAND_FORMAT = "/%s %s";
    public static final String DEFAULT_TOOLS = "Skill,Read,Write,Edit,Glob,Grep,Bash(python3:*)";

    private ClaudeCliSkill() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static ClaudeCliResult run(ClaudeCliSkillRequest request, ClaudeCliOptions options) {
        Objects.requireNonNull(request, "request must not be null");
        Objects.requireNonNull(options, "options must not be null");
        var tools = request.allowedTools() == null || request.allowedTools().isBlank()
                ? DEFAULT_TOOLS
                : request.allowedTools();
        var command = ClaudeCliCommand.skill(options, tools).effort().maxTurns();
        var append = request.appendSystemPrompt();
        if (append == null) {
            return execute(command, request, options);
        }
        return ClaudeCliProcess.withSystemFile(append, file -> {
            command.appendSystemPromptFile(file.toString());
            return execute(command, request, options);
        });
    }

    public static String name(String raw) {
        var name = raw.strip().replaceFirst("^/", "");
        if (name.isEmpty() || name.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Skill name must be a single token, got '" + raw + "'");
        }
        return name;
    }

    static String prompt(String skillName, String prompt) {
        if (skillName == null || skillName.isBlank()) {
            return prompt;
        }
        return COMMAND_FORMAT.formatted(name(skillName), prompt);
    }

    private static ClaudeCliResult execute(
            ClaudeCliCommand command, ClaudeCliSkillRequest request, ClaudeCliOptions options) {
        return ClaudeCliProcess.parse(ClaudeCliProcess.execute(
                command.build(), prompt(request.skill(), request.prompt()), request.workDir(), options));
    }
}
