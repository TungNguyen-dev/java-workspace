package tungnn.tutor.java.ai.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.metadata.EmptyUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import tungnn.tutor.java.ai.chat.client.LlmClient;
import tungnn.tutor.java.ai.chat.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmProvider;

class LlmClientChatTest {

    @Test
    void shouldReturnTheTextAndTheReportedTokens() {
        var chat = new LlmClientChat(client(prompt -> new ChatResponse(
                List.of(new Generation(new AssistantMessage("xin chào"))),
                ChatResponseMetadata.builder().usage(new DefaultUsage(120, 30)).build())));

        var reply = chat.chatWithUsage("system", "user");

        assertThat(reply.text()).isEqualTo("xin chào");
        assertThat(reply.inputTokens()).isEqualTo(120);
        assertThat(reply.outputTokens()).isEqualTo(30);
        assertThat(reply.hasTokens()).isTrue();
    }

    @Test
    void shouldTreatEmptyUsageAsNotReported() {
        var chat = new LlmClientChat(client(prompt -> new ChatResponse(
                List.of(new Generation(new AssistantMessage("ok"))),
                ChatResponseMetadata.builder().usage(new EmptyUsage()).build())));

        var reply = chat.chatWithUsage(null, "user");

        assertThat(reply.text()).isEqualTo("ok");
        assertThat(reply.hasTokens()).isFalse();
    }

    @Test
    void shouldKeepThePromptTokensAsReportedBySpringAiForEveryProvider() {
        Function<Prompt, ChatResponse> answer = prompt -> new ChatResponse(
                List.of(new Generation(new AssistantMessage("ok"))),
                ChatResponseMetadata.builder()
                        .usage(new DefaultUsage(5300, 20, 5320, null, 5000L, 200L))
                        .build());

        var anthropic = new LlmClientChat(client(LlmProvider.ANTHROPIC, answer)).chatWithUsage(null, "u");
        var openAi = new LlmClientChat(client(LlmProvider.OPENAI, answer)).chatWithUsage(null, "u");

        assertThat(anthropic.inputTokens()).isEqualTo(5300);
        assertThat(anthropic.cacheReadTokens()).isEqualTo(5000);
        assertThat(openAi.inputTokens()).isEqualTo(5300);
    }

    @Test
    void shouldSkipABlankSystemMessageAndReturnNullWithoutAResult() {
        var seen = new java.util.concurrent.atomic.AtomicReference<Prompt>();
        var chat = new LlmClientChat(client(prompt -> {
            seen.set(prompt);
            return new ChatResponse(List.of());
        }));

        var reply = chat.chatWithUsage("  ", "user");

        assertThat(seen.get().getInstructions()).hasSize(1);
        assertThat(reply.text()).isNull();
    }

    private static LlmClient client(Function<Prompt, ChatResponse> answer) {
        return client(LlmProvider.DEEPSEEK, answer);
    }

    private static LlmClient client(LlmProvider provider, Function<Prompt, ChatResponse> answer) {
        var model = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return answer.apply(prompt);
            }

            @Override
            public ChatOptions getOptions() {
                return ChatOptions.builder().model("deepseek-flash").build();
            }
        };
        return LlmClientUtils.of(model, provider);
    }
}
