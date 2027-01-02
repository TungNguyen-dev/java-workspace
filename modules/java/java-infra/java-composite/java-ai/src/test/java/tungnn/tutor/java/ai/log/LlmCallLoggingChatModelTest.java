package tungnn.tutor.java.ai.log;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.annotation.Tool;
import reactor.core.publisher.Flux;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.model.ChatMetadataKeys;
import tungnn.tutor.java.ai.model.ChatModelFailure;
import tungnn.tutor.java.ai.provider.LlmProvider;

class LlmCallLoggingChatModelTest {

    private final List<String> records = new ArrayList<>();

    private static ChatResponse response(AssistantMessage message) {
        return ChatResponse.builder()
                .generations(List.of(new Generation(message)))
                .build();
    }

    private static ChatResponse response(String text) {
        return response(new AssistantMessage(text));
    }

    private static ChatResponse withUsage(String text, int input, int output, double cost) {
        return ChatResponse.builder()
                .generations(List.of(new Generation(new AssistantMessage(text))))
                .metadata(ChatResponseMetadata.builder()
                        .usage(new DefaultUsage(input, output))
                        .keyValue(ChatMetadataKeys.COST_USD, cost)
                        .build())
                .build();
    }

    private LlmCallLoggingChatModel logging(ChatModel model) {
        return logging(model, records::add);
    }

    private static LlmCallLoggingChatModel logging(ChatModel model, Consumer<String> sink) {
        return new LlmCallLoggingChatModel(model, LlmProvider.OPENAI, sink);
    }

    private static ChatModel answering(Function<Prompt, ChatResponse> answer) {
        return answer::apply;
    }

    private static ChatModel streaming(Flux<ChatResponse> flux) {
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                return flux;
            }
        };
    }

    @Test
    void shouldLogTheUsageAndCostOfACall() {
        var response = withUsage("hello", 12, 3, 0.01);

        assertThat(logging(answering(prompt -> response)).call(new Prompt("hi")))
                .isSameAs(response);

        assertThat(records)
                .singleElement()
                .asString()
                .contains(" chat OK\n")
                .contains("tokens: input 12, cacheRead 0, output 3, thinking n/a")
                .contains("cost: $0.010000")
                .contains("===== reply =====\nhello\n");
    }

    @Test
    void shouldRethrowTheSameFailureAndLogThePartialUsage() {
        var failure = new ChatModelFailure(new IllegalStateException("boom"), withUsage("", 8, 1, 0.2));
        var model = logging(answering(prompt -> {
            throw failure;
        }));

        assertThatThrownBy(() -> model.call(new Prompt("hi"))).isSameAs(failure);

        assertThat(records)
                .singleElement()
                .asString()
                .contains(" chat FAILED\n")
                .contains("tokens: input 8")
                .contains("cost: $0.200000")
                .contains("error: java.lang.IllegalStateException: boom");
    }

    @Test
    void shouldNotBreakTheCallWhenTheSinkFails() {
        var response = response("ok");
        var model = logging(answering(prompt -> response), record -> {
            throw new IllegalStateException("disk full");
        });

        assertThat(model.call(new Prompt("hi"))).isSameAs(response);
    }

    @Test
    void shouldDelegateTheOptions() {
        var options = ChatOptions.builder().model("m").build();
        var defaults = ChatOptions.builder().model("d").build();
        var model = logging(new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return response("ok");
            }

            @Override
            public ChatOptions getOptions() {
                return options;
            }

            @Override
            @SuppressWarnings("deprecation")
            public ChatOptions getDefaultOptions() {
                return defaults;
            }
        });

        assertThat(model.getOptions()).isSameAs(options);
        assertThat(model.getDefaultOptions()).isSameAs(defaults);
    }

    @Test
    void shouldLogACompletedStreamOncePerSubscription() {
        var model = logging(streaming(Flux.just(response("Hel"), response("lo"), withUsage("", 5, 2, 0.1))));
        var flux = model.stream(new Prompt("hi"));

        flux.collectList().block();

        assertThat(records)
                .singleElement()
                .asString()
                .contains(" stream OK\n")
                .contains("tokens: input 5, cacheRead 0, output 2")
                .contains("cost: $0.100000")
                .contains("===== reply =====\nHello\n");

        flux.collectList().block();

        assertThat(records).hasSize(2);
        assertThat(records.getLast()).contains("===== reply =====\nHello\n");
    }

    @Test
    void shouldLogAFailedStreamOnceAndKeepTheException() {
        var failure = new ChatModelFailure(new IllegalStateException("cut"), withUsage("", 8, 1, 0.2));
        var model = logging(streaming(Flux.concat(Flux.just(response("par")), Flux.error(failure))));

        assertThatThrownBy(() -> model.stream(new Prompt("hi")).collectList().block())
                .isSameAs(failure);

        assertThat(records)
                .singleElement()
                .asString()
                .contains(" stream FAILED\n")
                .contains("cost: $0.200000")
                .contains("error: java.lang.IllegalStateException: cut")
                .contains("===== reply =====\npar\n");
    }

    @Test
    void shouldLogACancelledStreamOnce() {
        var model = logging(streaming(Flux.concat(Flux.just(response("first")), Flux.never())));

        model.stream(new Prompt("hi")).take(1).collectList().block();

        assertThat(records)
                .singleElement()
                .asString()
                .contains(" stream CANCELLED\n")
                .contains("===== reply =====\nfirst\n");
    }

    public static class Calculator {
        @Tool(description = "Adds two numbers")
        public int add(int a, int b) {
            return a + b;
        }
    }

    private static ChatModel toolUsingModel() {
        var toolCall = new AssistantMessage.ToolCall("c1", "function", "add", "{\"a\":2,\"b\":3}");
        Function<Prompt, ChatResponse> answer =
                prompt -> prompt.getInstructions().stream().anyMatch(ToolResponseMessage.class::isInstance)
                        ? response("The sum is 5")
                        : response(AssistantMessage.builder()
                                .content("")
                                .toolCalls(List.of(toolCall))
                                .build());
        return new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return answer.apply(prompt);
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                return Flux.just(answer.apply(prompt));
            }

            @Override
            public ChatOptions getOptions() {
                return ToolCallingChatOptions.builder().build();
            }
        };
    }

    @Test
    void shouldLogEveryToolRound() {
        var client = LlmClientUtils.of(logging(toolUsingModel()), LlmProvider.OPENAI);

        var text = client.chatClient()
                .prompt()
                .user("2+3?")
                .tools(new Calculator())
                .call()
                .content();

        assertThat(text).isEqualTo("The sum is 5");
        assertThat(records).hasSize(2);
        assertThat(records.get(0)).contains("tools: add\n").contains("[tool call add c1]\n{\"a\":2,\"b\":3}");
        assertThat(records.get(1))
                .contains("===== tool =====")
                .contains("[tool result add c1]\n5")
                .contains("===== reply =====\nThe sum is 5\n");
    }

    @Test
    void shouldLogEveryToolRoundOfAStream() {
        var client = LlmClientUtils.of(logging(toolUsingModel()), LlmProvider.OPENAI);

        client.chatClient().prompt().user("2+3?").tools(new Calculator()).stream()
                .content()
                .collectList()
                .block();

        assertThat(records).hasSize(2).allMatch(record -> record.contains(" stream OK\n"));
    }
}
