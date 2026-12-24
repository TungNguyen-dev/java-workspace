package tungnn.tutor.java.tool.doctrans.tcm.core;

import java.util.Map;
import tungnn.tutor.java.ai.config.LlmSettings;

public record StepModels(Map<StepId, LlmSettings> specs, TranslationEngine engine, String translateSkill) {

    public StepModels {
        specs = Map.copyOf(specs);
    }

    public StepModels(Map<StepId, LlmSettings> specs, TranslationEngine engine) {
        this(specs, engine, null);
    }

    public LlmSettings translateSpec() {
        return specs.get(StepId.TRANSLATE);
    }
}
