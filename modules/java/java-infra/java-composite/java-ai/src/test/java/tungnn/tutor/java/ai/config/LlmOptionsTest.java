package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;

class LlmOptionsTest {

    @Test
    void shouldRecognizeTheLlmFlags() {
        assertThat(LlmOptions.isOption("--provider")).isTrue();
        assertThat(LlmOptions.isOption("--temperature")).isTrue();
        assertThat(LlmOptions.isOption("--skill")).isFalse();
        assertThat(LlmOptions.isOption(null)).isFalse();
    }

    @Test
    void shouldSetOneFieldAtATime() {
        var options = LlmOptions.NONE.withOption("--provider", "deepseek").with("model", "deepseek-v4-flash");

        assertThat(options).isEqualTo(new LlmOptions("deepseek", "deepseek-v4-flash", null, null));
        assertThatThrownBy(() -> options.with("skill", "x")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldBuildSettingsFromAllFourFields() {
        var settings = new LlmOptions("claude-chat", "claude-sonnet-5.5", "low", null).settings();

        assertThat(settings)
                .isEqualTo(new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_SONNET_5_5, LlmEffort.LOW, null));
    }

    @Test
    void shouldFillMissingFieldsFromTheFallback() {
        var fallback = new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_SONNET_5_5);

        var settings = new LlmOptions(null, null, "high", null).settings(fallback);

        assertThat(settings.provider()).isEqualTo(LlmProvider.CLAUDE_CHAT);
        assertThat(settings.model()).isEqualTo(LlmModel.CLAUDE_SONNET_5_5);
        assertThat(settings.effort()).isEqualTo(LlmEffort.HIGH);
    }

    @Test
    void shouldGiveNoSettingsWhenNothingIsSet() {
        assertThat(LlmOptions.NONE.settings()).isNull();
    }

    @Test
    void shouldFailWhenOnlyTheEffortIsSetWithoutFallback() {
        assertThatThrownBy(() -> new LlmOptions(null, null, "low", null).settings())
                .isInstanceOf(IllegalArgumentException.class);
    }
}
