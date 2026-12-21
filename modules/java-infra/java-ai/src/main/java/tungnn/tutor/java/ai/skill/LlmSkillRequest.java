package tungnn.tutor.java.ai.skill;

import java.nio.file.Path;
import java.util.Objects;

public record LlmSkillRequest(String skill, String prompt, String systemPrompt, Path workDir) {
    public LlmSkillRequest {
        Objects.requireNonNull(prompt, "prompt must not be null");
        Objects.requireNonNull(workDir, "workDir must not be null");
    }
}
