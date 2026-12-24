package tungnn.tutor.java.tool.doctrans.tcm.core;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.provider.LlmProvider;

class TranslationEngineTest {

    @Test
    void shouldTakeTheEngineFromTheProvider() {
        assertThat(TranslationEngine.of(LlmProvider.CLAUDE_SKILL)).isEqualTo(TranslationEngine.CLAUDE_SKILL);
        assertThat(TranslationEngine.of(LlmProvider.CLAUDE_SESSION)).isEqualTo(TranslationEngine.CLAUDE_SESSION);
        assertThat(TranslationEngine.of(LlmProvider.CLAUDE_CHAT)).isEqualTo(TranslationEngine.LLM);
        assertThat(TranslationEngine.of(LlmProvider.DEEPSEEK)).isEqualTo(TranslationEngine.LLM);
    }

    @Test
    void shouldNameTheEnginesAfterTheProviders() {
        assertThat(TranslationEngine.CLAUDE_SKILL.cliName()).isEqualTo("claude-skill");
        assertThat(TranslationEngine.CLAUDE_SESSION.cliName()).isEqualTo("claude-session");
        assertThat(TranslationEngine.LLM.cliName()).isEqualTo("llm");
    }
}
