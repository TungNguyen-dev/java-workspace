package tungnn.tutor.java.tool.tcmbooktrans.service;

import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.tool.tcmbooktrans.core.translate.ClaudeSkillTranslator;
import tungnn.tutor.java.tool.tcmbooktrans.utils.ChatSpecUtils;

public record ClaudeEngineSettings(
        Supplier<ClaudeSkillTranslator> skillTranslator, Supplier<ClaudeCliOptions> sessionOptions) {

    public ClaudeEngineSettings {
        Objects.requireNonNull(skillTranslator, "skillTranslator must not be null");
        Objects.requireNonNull(sessionOptions, "sessionOptions must not be null");
    }

    public static ClaudeEngineSettings fromEnv(UnaryOperator<String> env, String model, String effort) {
        return new ClaudeEngineSettings(
                () -> ClaudeSkillTranslator.fromEnv(env, model, effort),
                () -> ChatSpecUtils.claudeSessionOptions(env, model, effort));
    }

    public static ClaudeEngineSettings withSkill(Supplier<ClaudeSkillTranslator> skillTranslator) {
        return new ClaudeEngineSettings(
                skillTranslator, () -> ChatSpecUtils.claudeSessionOptions(System::getenv, null, null));
    }
}
