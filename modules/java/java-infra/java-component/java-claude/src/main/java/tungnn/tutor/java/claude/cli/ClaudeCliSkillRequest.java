package tungnn.tutor.java.claude.cli;

import java.nio.file.Path;
import java.util.Objects;

public record ClaudeCliSkillRequest(
        String skill, String prompt, String appendSystemPrompt, Path workDir, String allowedTools) {
    public ClaudeCliSkillRequest {
        Objects.requireNonNull(prompt, "prompt must not be null");
        Objects.requireNonNull(workDir, "workDir must not be null");
    }

    public static ClaudeCliSkillRequest of(String skill, String prompt, String appendSystemPrompt, Path workDir) {
        return new ClaudeCliSkillRequest(skill, prompt, appendSystemPrompt, workDir, null);
    }
}
