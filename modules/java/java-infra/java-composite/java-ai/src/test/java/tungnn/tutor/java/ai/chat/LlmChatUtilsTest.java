package tungnn.tutor.java.ai.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;

class LlmChatUtilsTest {

    @Test
    void shouldTellApartTheServersOfOneProvider() {
        var spec = new LlmSettings(LlmProvider.OLLAMA_OPENAI, LlmModel.QWEN2_5_3B);
        Map<String, String> other = Map.of("OLLAMA_BASE_URL", "http://other:1234/v1");

        assertThat(LlmChatUtils.endpointOf(spec, other::get))
                .contains("http://other:1234/v1")
                .isNotEqualTo(LlmChatUtils.endpointOf(spec, key -> null));
    }

    @Test
    void shouldReadTheConcurrencyFromTheNewNameOnly() {
        assertThat(LlmChatUtils.claudeCliConcurrency(Map.of("CLAUDE_CLI_CONCURRENCY", "4")::get))
                .isEqualTo(4);
        assertThat(LlmChatUtils.claudeCliConcurrency(Map.of("DOCTRANS_CLAUDE_CLI_CONCURRENCY", "4")::get))
                .isEqualTo(LlmChatUtils.DEFAULT_CLAUDE_CLI_CONCURRENCY);
    }

    @Test
    void shouldKeepTheCacheKeyAsSpecThenEndpoint() {
        var spec = new LlmSettings(LlmProvider.DEEPSEEK, LlmModel.DEEPSEEK_V4_FLASH);

        assertThat(LlmChatUtils.specKey(spec, key -> null))
                .isEqualTo("deepseek:"
                        + LlmModel.DEEPSEEK_V4_FLASH.id()
                        + "|"
                        + LlmChatUtils.endpointOf(spec, key -> null));
        assertThat(LlmChatUtils.specKey(spec, key -> null))
                .startsWith("deepseek:" + LlmModel.DEEPSEEK_V4_FLASH.id() + "|");
    }

    @Test
    void shouldAppendTheEffortToTheCacheKeyOnly() {
        var plain = new LlmSettings(LlmProvider.CLAUDE_CHAT, LlmModel.CLAUDE_SONNET_5_5);
        var high = plain.withEffort(LlmEffort.HIGH);

        assertThat(LlmChatUtils.specKey(plain, key -> null))
                .startsWith("claude-chat:" + LlmModel.CLAUDE_SONNET_5_5.id() + "|");
        assertThat(LlmChatUtils.specKey(high, key -> null))
                .startsWith("claude-chat:" + LlmModel.CLAUDE_SONNET_5_5.id() + "@high|");
    }
}
