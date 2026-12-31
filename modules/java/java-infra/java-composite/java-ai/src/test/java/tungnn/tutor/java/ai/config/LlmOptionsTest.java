package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.foundation.cli.ArgsSpec;
import tungnn.tutor.java.foundation.cli.ArgsUtils;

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
    void shouldReadTheFieldsFromParsedArguments() {
        var spec = ArgsSpec.builder().value(LlmOptions.FIELDS).build();
        var parsed = ArgsUtils.parse(
                new String[] {"--provider", "deepseek", "--model=m", "--effort", "low", "--temperature", "0.2"}, spec);

        assertThat(LlmOptions.from(parsed)).isEqualTo(new LlmOptions("deepseek", "m", "low", "0.2"));
        assertThat(LlmOptions.from(ArgsUtils.parse(new String[0], spec))).isEqualTo(LlmOptions.NONE);
    }

    @Test
    void shouldReadFieldsFromRenamedOptions() {
        var spec = ArgsSpec.builder()
                .value("provider", "llm-model", "effort", "temperature")
                .build();
        var parsed = ArgsUtils.parse(new String[] {"--llm-model", "m"}, spec);

        var options = LlmOptions.from(parsed, field -> field.equals(LlmOptions.MODEL) ? "llm-model" : field);

        assertThat(options).isEqualTo(new LlmOptions(null, "m", null, null));
    }

    @Test
    void shouldBuildSettingsFromAllFourFields() {
        var settings = new LlmOptions("claude-cli", "claude-sonnet-5.6", "low", null).settings();

        assertThat(settings)
                .isEqualTo(new LlmSettings(LlmProvider.CLAUDE_CLI, LlmModel.CLAUDE_SONNET_5_6, LlmEffort.LOW, null));
    }

    @Test
    void shouldFillMissingFieldsFromTheFallback() {
        var fallback = new LlmSettings(LlmProvider.CLAUDE_CLI, LlmModel.CLAUDE_SONNET_5_6);

        var settings = new LlmOptions(null, null, "high", null).settings(fallback);

        assertThat(settings.provider()).isEqualTo(LlmProvider.CLAUDE_CLI);
        assertThat(settings.model()).isEqualTo(LlmModel.CLAUDE_SONNET_5_6);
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
