package tungnn.tutor.java.ai.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.config.LlmSpec;

class LlmChatUtilsTest {

    @Test
    void shouldTellApartTheServersOfOneProvider() {
        var spec = LlmSpec.parse("lm-studio:model");
        Map<String, String> other = Map.of("LM_STUDIO_BASE_URL", "http://other:1234/v1");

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
        var spec = LlmSpec.parse("deepseek:deepseek-chat");

        assertThat(LlmChatUtils.specKey(spec, key -> null))
                .isEqualTo("deepseek:deepseek-chat|" + LlmChatUtils.endpointOf(spec, key -> null));
        assertThat(LlmChatUtils.specKey(spec, key -> null)).startsWith("deepseek:deepseek-chat|");
    }
}
