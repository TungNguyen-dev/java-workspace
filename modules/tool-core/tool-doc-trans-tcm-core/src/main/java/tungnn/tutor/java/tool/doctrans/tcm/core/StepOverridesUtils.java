package tungnn.tutor.java.tool.doctrans.tcm.core;

import java.util.function.Function;
import tungnn.tutor.java.ai.config.LlmOptions;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.tool.llm.LlmChoice;
import tungnn.tutor.java.tool.llm.LlmInput;

public final class StepOverridesUtils {

    private StepOverridesUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static StepLlmOptions of(LlmChoice shared, Function<StepId, LlmInput> perStep) {
        var settings = shared.toSettings();
        var full = optionsOf(settings);
        // an engine provider such as claude-session is for translate, the other steps get the same
        // claude-chat model
        var plain = optionsOf(settings.asChat());
        var overrides = StepLlmOptions.NONE.withDefaults(full);
        for (var step : StepId.values()) {
            if (!step.usesLlm()) {
                continue;
            }
            var own = perStep.apply(step);
            var options = new LlmOptions(own.provider(), own.model(), own.effort(), own.temperature());
            // every step gets an override, so a TCM_LLM_<STEP>_* variable cannot replace what the
            // form shows
            overrides = overrides.withStep(
                    step, LlmOptions.NONE.equals(options) ? (step == StepId.TRANSLATE ? full : plain) : options);
        }
        return overrides;
    }

    private static LlmOptions optionsOf(LlmSettings settings) {
        return new LlmOptions(
                settings.provider().cliName(),
                settings.model().key(),
                settings.effort() == null ? null : settings.effort().key(),
                settings.temperature() == null ? null : String.valueOf(settings.temperature()));
    }
}
