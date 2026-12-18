package tungnn.tutor.java.tool.doctrans.tcm.core;

import java.util.Map;
import tungnn.tutor.java.ai.config.LlmSpec;

public record StepModels(Map<StepId, LlmSpec> specs, TranslationEngine engine, String translateSkill) {

    public StepModels {
        specs = Map.copyOf(specs);
    }

    public StepModels(Map<StepId, LlmSpec> specs, TranslationEngine engine) {
        this(specs, engine, null);
    }

    public LlmSpec translateSpec() {
        return specs.get(StepId.TRANSLATE);
    }
}
