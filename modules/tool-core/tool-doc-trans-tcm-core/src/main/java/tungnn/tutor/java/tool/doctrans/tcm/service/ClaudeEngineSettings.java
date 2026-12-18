package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.tool.doctrans.tcm.core.ChatSpecUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.ClaudeSkillTranslator;

public record ClaudeEngineSettings(
        Supplier<ClaudeSkillTranslator> skillTranslator, Supplier<ClaudeCliOptions> sessionOptions) {

    public ClaudeEngineSettings {
        Objects.requireNonNull(skillTranslator, "skillTranslator must not be null");
        Objects.requireNonNull(sessionOptions, "sessionOptions must not be null");
    }

    public static ClaudeEngineSettings fromEnv(UnaryOperator<String> env, LlmSpec translateSpec) {
        return fromEnv(env, translateSpec, null);
    }

    public static ClaudeEngineSettings fromEnv(UnaryOperator<String> env, LlmSpec translateSpec, String skill) {
        var model = translateSpec == null ? null : translateSpec.model();
        var effort = translateSpec == null ? null : translateSpec.effort();
        return new ClaudeEngineSettings(
                () -> ClaudeSkillTranslator.fromEnv(env, model, effort, skill),
                () -> ChatSpecUtils.claudeSessionOptions(env, model, effort));
    }

    public static ClaudeEngineSettings withSkill(Supplier<ClaudeSkillTranslator> skillTranslator) {
        return new ClaudeEngineSettings(
                skillTranslator, () -> ChatSpecUtils.claudeSessionOptions(System::getenv, null, null));
    }
}
