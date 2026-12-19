package tungnn.tutor.java.ai.advisor.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.model.ChatMetadataKeys;
import tungnn.tutor.java.ai.model.ChatModelFailure;
import tungnn.tutor.java.ai.provider.LlmProvider;

class ChatUsageAdvisorTest {

    private final ChatUsage usage = new ChatUsage();

    @Test
    void shouldRecordTheTokensOfAnAnswer() {
        var client = client(prompt -> response("ok", new DefaultUsage(100, 20), null));

        assertThat(client.chat("s", "u")).isEqualTo("ok");

        assertThat(usage.calls()).isEqualTo(1);
        assertThat(usage.inputTokens()).isEqualTo(100);
        assertThat(usage.outputTokens()).isEqualTo(20);
    }

    @Test
    void shouldRecordTheSpentTokensOfAFailureAndRethrowTheCause() {
        var client = client(prompt -> {
            throw new ChatModelFailure(
                    new IllegalStateException("limit"), response(null, new DefaultUsage(900, 300), 0.02));
        });

        assertThatThrownBy(() -> client.chat("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("limit");

        assertThat(usage.failures()).isEqualTo(1);
        assertThat(usage.inputTokens()).isEqualTo(900);
        assertThat(usage.costUsd()).isEqualTo(0.02);
    }

    @Test
    void shouldCountAFailureWithoutUsageOnlyAsAFailure() {
        var client = client(prompt -> {
            throw new IllegalArgumentException("boom");
        });

        assertThatThrownBy(() -> client.chat("s", "u")).isInstanceOf(IllegalArgumentException.class);

        assertThat(usage.calls()).isEqualTo(1);
        assertThat(usage.failures()).isEqualTo(1);
        assertThat(usage.unreportedCalls()).isZero();
    }

    private tungnn.tutor.java.ai.client.LlmClient client(Function<Prompt, ChatResponse> answer) {
        ChatModel model = answer::apply;
        return LlmClientUtils.of(model, LlmProvider.DEEPSEEK).withAdvisors(new ChatUsageAdvisor(usage));
    }

    private static ChatResponse response(String text, DefaultUsage usage, Double costUsd) {
        var metadata = ChatResponseMetadata.builder().usage(usage);
        if (costUsd != null) {
            metadata.keyValue(ChatMetadataKeys.COST_USD, costUsd);
        }
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))), metadata.build());
    }
}
