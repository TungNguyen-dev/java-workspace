package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.model.ClaudeCliSessionChatModel;
import tungnn.tutor.java.tool.doctrans.tcm.core.translate.ClaudeSkillTranslator;

public record ClaudeEngineSettings(
        Supplier<ClaudeSkillTranslator> skillTranslator, Supplier<ClaudeCliSessionChatModel> sessionModel) {

    public ClaudeEngineSettings {
        Objects.requireNonNull(skillTranslator, "skillTranslator must not be null");
        Objects.requireNonNull(sessionModel, "sessionModel must not be null");
    }

    public static ClaudeEngineSettings fromEnv(UnaryOperator<String> env, LlmSettings translateSpec) {
        return fromEnv(env, translateSpec, null);
    }

    public static ClaudeEngineSettings fromEnv(UnaryOperator<String> env, LlmSettings translateSpec, String skill) {
        var model = translateSpec == null ? null : translateSpec.model();
        var effort = translateSpec == null ? null : translateSpec.effort();
        return new ClaudeEngineSettings(
                () -> ClaudeSkillTranslator.fromEnv(env, model, effort, skill),
                () -> ClaudeCliSessionChatModel.create(translateSpec, env));
    }

    public static ClaudeEngineSettings withSkill(Supplier<ClaudeSkillTranslator> skillTranslator) {
        return new ClaudeEngineSettings(skillTranslator, () -> ClaudeCliSessionChatModel.create(null, System::getenv));
    }
}
