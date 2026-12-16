package tungnn.tutor.java.tool.tcmbooktrans.util;

import java.util.Map;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.TranslateEngine;

public record StepModels(Map<Step, LlmSpec> specs, TranslateEngine engine) {

    public StepModels {
        specs = Map.copyOf(specs);
    }

    public LlmSpec translateSpec() {
        return specs.get(Step.TRANSLATE_SEGMENTS);
    }
}
