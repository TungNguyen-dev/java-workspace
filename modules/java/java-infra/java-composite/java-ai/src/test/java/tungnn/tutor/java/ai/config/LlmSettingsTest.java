package tungnn.tutor.java.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;

class LlmSettingsTest {

    @Test
    void shouldBuildFromSeparateTexts() {
        var settings = LlmSettings.of("claude-chat", "claude-sonnet-5.6", "high", null);

        assertThat(settings.provider()).isEqualTo(LlmProvider.CLAUDE_CHAT);
        assertThat(settings.model()).isEqualTo(LlmModel.CLAUDE_SONNET_5_6);
        assertThat(settings.effort()).isEqualTo(LlmEffort.HIGH);
        assertThat(settings.temperature()).isNull();
    }

    @Test
    void shouldBeNullWhenNothingIsSet() {
        assertThat(LlmSettings.of(null, " ", "", null)).isNull();
    }

    @Test
    void shouldRunAClaudeModelOnEveryClaudeProvider() {
        for (var provider : new String[] {"claude-chat", "claude-session", "claude-skill", "anthropic"}) {
            assertThat(LlmSettings.of(provider, "claude-haiku-5.5", null, null).provider())
                    .isEqualTo(LlmProvider.from(provider));
        }
    }

    @Test
    void shouldRejectAModelTheProviderDoesNotRun() {
        assertThatThrownBy(() -> LlmSettings.of("deepseek", "claude-opus-5.6", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("deepseek does not run claude-opus-5.6")
                .hasMessageContaining("deepseek-v4-flash");
    }

    @Test
    void shouldRejectAnEffortTheModelOrProviderDoesNotTake() {
        assertThatThrownBy(() -> LlmSettings.of("ollama", "qwen3-4b", "low", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not take an effort");
        assertThatThrownBy(() -> LlmSettings.of("deepseek", "deepseek-v4-flash", "low", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not take the effort 'low'")
                .hasMessageContaining("[high, max]");
        assertThatThrownBy(() -> LlmSettings.of("claude-chat", "claude-opus-5.6", "ultra", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown effort 'ultra'");
    }

    @Test
    void shouldCheckTheTemperatureAgainstTheProvider() {
        assertThat(LlmSettings.of("anthropic", "claude-opus-5.6", null, "0.7").temperature())
                .isEqualTo(0.7);
        assertThatThrownBy(() -> LlmSettings.of("anthropic", "claude-opus-5.6", null, "1.5"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outside 0..1.0");
        assertThatThrownBy(() -> LlmSettings.of("claude-chat", "claude-opus-5.6", null, "0.2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not take a temperature");
        assertThatThrownBy(() -> LlmSettings.of("deepseek", "deepseek-v4-flash", null, "hot"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid temperature");
    }

    @Test
    void shouldNeedBothProviderAndModel() {
        assertThatThrownBy(() -> LlmSettings.of(null, "claude-opus-5.6", null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provider is missing");
        assertThatThrownBy(() -> LlmSettings.of("deepseek", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("model is missing");
        assertThatThrownBy(() -> LlmSettings.of(null, null, "low", null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldFillTheMissingFieldsFromTheFallback() {
        var fallback = LlmSettings.of("claude-chat", "claude-sonnet-5.6", "high", null);

        var effortOnly = LlmSettings.resolve(null, null, "low", null, fallback);
        var otherProvider = LlmSettings.resolve("claude-session", null, null, null, fallback);
        var otherModel = LlmSettings.resolve("deepseek", "deepseek-v4-flash", null, null, fallback);

        assertThat(effortOnly).isEqualTo(fallback.withEffort(LlmEffort.LOW));
        assertThat(otherProvider.provider()).isEqualTo(LlmProvider.CLAUDE_SESSION);
        assertThat(otherProvider.effort()).isEqualTo(LlmEffort.HIGH);
        assertThat(otherModel.effort()).isEqualTo(LlmEffort.HIGH);
        assertThat(LlmSettings.resolve(null, null, null, null, fallback)).isEqualTo(fallback);
    }

    @Test
    void shouldDropAFallbackEffortTheNewModelCannotTake() {
        var fallback = LlmSettings.of("claude-chat", "claude-sonnet-5.6", "xhigh", null);

        assertThat(LlmSettings.resolve("ollama", "qwen3-4b", null, null, fallback)
                        .effort())
                .isNull();
    }

    @Test
    void shouldReadTheFourKeysOfAPrefix() {
        var env = Map.of(
                "X_PROVIDER", "gemini",
                "X_MODEL", "gemini-3.6-flash",
                "X_EFFORT", "medium",
                "X_TEMPERATURE", "0.3");

        assertThat(LlmSettings.fromEnv(env::get, "X"))
                .isEqualTo(new LlmSettings(LlmProvider.GOOGLE_GENAI, LlmModel.GEMINI_3_6_FLASH, LlmEffort.MEDIUM, 0.3));
        assertThat(LlmSettings.fromEnv(env::get, "Y")).isNull();
    }

    @Test
    void shouldHandOverToChatWithoutTheEngine() {
        var skill = LlmSettings.of("claude-skill", "claude-opus-5.6", "high", null);

        assertThat(skill.asChat())
                .isEqualTo(new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_OPUS_5_6, LlmEffort.HIGH, null));
        assertThat(LlmSettings.of("anthropic", "claude-opus-5.6", null, null)
                        .asChat()
                        .provider())
                .isEqualTo(LlmProvider.ANTHROPIC);
    }

    @Test
    void shouldWriteTheCacheKeyText() {
        assertThat(LlmSettings.of("claude-chat", "claude-sonnet-5.6", null, null)
                        .toString())
                .isEqualTo("claude-chat:" + LlmModel.CLAUDE_SONNET_5_6.id());
        assertThat(LlmSettings.of("claude-chat", "claude-sonnet-5.6", "low", null)
                        .toString())
                .isEqualTo("claude-chat:" + LlmModel.CLAUDE_SONNET_5_6.id() + "@low");
        assertThat(LlmSettings.of("anthropic", "claude-sonnet-5.6", "low", "0.5")
                        .toString())
                .isEqualTo("anthropic:" + LlmModel.CLAUDE_SONNET_5_6.id() + "@low~0.5");
    }

    @Test
    void shouldRejectALegacyKey() {
        assertThatThrownBy(() -> LlmSettings.requireNoLegacy(Map.of("OLD", "x")::get, "OLD", "NEW_*"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("OLD is no longer supported, use NEW_*");
        LlmSettings.requireNoLegacy(key -> null, "OLD", "NEW_*");
    }
}
