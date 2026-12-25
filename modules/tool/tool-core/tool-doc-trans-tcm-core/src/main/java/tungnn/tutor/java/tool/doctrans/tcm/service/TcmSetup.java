package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.util.function.UnaryOperator;
import tungnn.tutor.java.tool.doctrans.tcm.core.ChatSpecUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepLlmOptions;
import tungnn.tutor.java.tool.doctrans.tcm.core.TranslationEngine;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GatePolicy;

public record TcmSetup(TcmTranslationService service, TranslationEngine engine) {

    public static TcmSetup of(
            StepLlmOptions overrides, UnaryOperator<String> env, String skill, boolean claudeSession) {
        var models = ChatSpecUtils.models(overrides, env, skill, claudeSession);
        var service = new TcmTranslationService(
                StepChats.of(models.specs(), env),
                GatePolicy.defaults(),
                ClaudeEngineSettings.fromEnv(env, models.translateSpec(), models.translateSkill()));
        return new TcmSetup(service, models.engine());
    }
}
