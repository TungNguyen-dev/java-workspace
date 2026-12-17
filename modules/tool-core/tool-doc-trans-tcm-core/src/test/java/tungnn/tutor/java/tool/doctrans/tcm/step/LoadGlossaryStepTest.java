package tungnn.tutor.java.tool.doctrans.tcm.step;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.doctrans.core.LanguageCode;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;
import tungnn.tutor.java.tool.doctrans.tcm.core.quality.GatePolicy;

class LoadGlossaryStepTest {

    private static PipelineState state(LanguageCode target, Set<StepId> steps) {
        return new PipelineState(Path.of("run"), "book", target, steps, GatePolicy.defaults(), new ArrayList<>());
    }

    @Test
    void shouldRunForVietnameseWithTheBuiltInGlossary() {
        var step = new LoadGlossaryStep(null);

        assertThat(step.skipReason(state(LanguageCode.VI, EnumSet.of(StepId.TRANSLATE))))
                .isEmpty();
    }

    @Test
    void shouldSkipWhenTheClaudeSkillTranslates() {
        var state = state(LanguageCode.VI, EnumSet.of(StepId.TRANSLATE));
        state.setClaudeSkill(true);

        assertThat(new LoadGlossaryStep(null).skipReason(state))
                .hasValueSatisfying(reason -> assertThat(reason).contains("Claude skill"));
    }

    @Test
    void shouldSkipWithoutTheTranslateStep() {
        var state = state(LanguageCode.VI, EnumSet.of(StepId.CORRECT_TEXT));

        assertThat(new LoadGlossaryStep(null).skipReason(state))
                .hasValueSatisfying(reason -> assertThat(reason).contains("translate step is not selected"));
    }

    @Test
    void shouldSkipWhenTheTargetIsChinese() {
        var state = state(LanguageCode.ZH, EnumSet.of(StepId.TRANSLATE));

        assertThat(new LoadGlossaryStep(null).skipReason(state))
                .hasValueSatisfying(reason -> assertThat(reason).contains("Chinese"));
    }

    @Test
    void shouldSkipForOtherTargetsWithoutAGlossaryFile() {
        var state = state(LanguageCode.EN, EnumSet.of(StepId.TRANSLATE));

        assertThat(new LoadGlossaryStep(null).skipReason(state))
                .hasValueSatisfying(reason -> assertThat(reason).contains("no glossary source"));
    }
}
