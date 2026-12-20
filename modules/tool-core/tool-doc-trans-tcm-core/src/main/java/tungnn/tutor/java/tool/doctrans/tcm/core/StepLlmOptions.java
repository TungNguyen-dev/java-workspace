package tungnn.tutor.java.tool.doctrans.tcm.core;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import tungnn.tutor.java.ai.config.LlmOptions;

public record StepLlmOptions(LlmOptions defaults, Map<StepId, LlmOptions> steps) {

    public static final StepLlmOptions NONE = new StepLlmOptions(LlmOptions.NONE, Map.of());

    public StepLlmOptions {
        defaults = defaults == null ? LlmOptions.NONE : defaults;
        var copy = new EnumMap<StepId, LlmOptions>(StepId.class);
        copy.putAll(steps);
        copy.keySet().forEach(StepLlmOptions::requireLlmStep);
        steps = Collections.unmodifiableMap(copy);
    }

    public LlmOptions forStep(StepId step) {
        return steps.getOrDefault(step, LlmOptions.NONE);
    }

    public StepLlmOptions withDefaults(LlmOptions options) {
        return new StepLlmOptions(options, steps);
    }

    public StepLlmOptions withStep(StepId step, LlmOptions options) {
        var changed = new EnumMap<StepId, LlmOptions>(StepId.class);
        changed.putAll(steps);
        changed.put(step, options);
        return new StepLlmOptions(defaults, changed);
    }

    public StepLlmOptions with(String key, String field, String value) {
        if (ChatSpecUtils.DEFAULT_KEY.equals(key)) {
            return withDefaults(defaults.with(field, value));
        }
        var step = StepId.byCliName(key);
        return withStep(step, forStep(step).with(field, value));
    }

    private static void requireLlmStep(StepId step) {
        if (!step.usesLlm()) {
            throw new IllegalArgumentException("Step '" + step.cliName() + "' does not use an LLM");
        }
    }
}
