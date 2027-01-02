package tungnn.tutor.java.ai.log;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;
import tungnn.tutor.java.ai.advisor.usage.ChatReply;
import tungnn.tutor.java.ai.advisor.usage.ChatUsageUtils;
import tungnn.tutor.java.ai.model.ChatModelFailure;
import tungnn.tutor.java.ai.provider.LlmProvider;

public final class LlmCallLoggingChatModel implements ChatModel {
    private static final Logger LOGGER = LoggerFactory.getLogger(LlmCallLoggingChatModel.class);

    private final ChatModel delegate;
    private final LlmProvider provider;
    private final Consumer<String> sink;
    private final BooleanSupplier enabled;

    LlmCallLoggingChatModel(ChatModel delegate, LlmProvider provider, Consumer<String> sink) {
        this(delegate, provider, sink, () -> true);
    }

    LlmCallLoggingChatModel(ChatModel delegate, LlmProvider provider, Consumer<String> sink, BooleanSupplier enabled) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.sink = Objects.requireNonNull(sink, "sink must not be null");
        this.enabled = Objects.requireNonNull(enabled, "enabled must not be null");
    }

    @Override
    public ChatOptions getOptions() {
        return delegate.getOptions();
    }

    @Override
    @SuppressWarnings("deprecation")
    public ChatOptions getDefaultOptions() {
        return delegate.getDefaultOptions();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        if (!enabled.getAsBoolean()) {
            return delegate.call(prompt);
        }
        var start = System.nanoTime();
        ChatResponse response;
        try {
            response = delegate.call(prompt);
        } catch (ChatModelFailure e) {
            log("chat", LlmCallLogUtils.Status.FAILED, prompt, () -> answerOf(e.partial()), start, e.original());
            throw e;
        } catch (RuntimeException | Error e) {
            log("chat", LlmCallLogUtils.Status.FAILED, prompt, () -> answerOf(null), start, e);
            throw e;
        }
        log("chat", LlmCallLogUtils.Status.OK, prompt, () -> answerOf(response), start, null);
        return response;
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.defer(() -> {
            if (!enabled.getAsBoolean()) {
                return delegate.stream(prompt);
            }
            var state = new StreamState(prompt, System.nanoTime());
            Flux<ChatResponse> responses;
            try {
                responses = delegate.stream(prompt);
            } catch (RuntimeException e) {
                state.failed(e);
                return Flux.error(e);
            }
            return responses
                    .doOnNext(state::accept)
                    .doOnError(state::failed)
                    .doOnComplete(() -> state.finish(LlmCallLogUtils.Status.OK, null))
                    .doOnCancel(() -> state.finish(LlmCallLogUtils.Status.CANCELLED, null));
        });
    }

    private void log(
            String kind,
            LlmCallLogUtils.Status status,
            Prompt prompt,
            Supplier<LlmCallLogUtils.Answer> answer,
            long start,
            Throwable error) {
        var elapsed = Duration.ofNanos(System.nanoTime() - start);
        LlmCallLogUtils.write(
                sink,
                () -> LlmCallLogUtils.formatChat(new LlmCallLogUtils.ChatCall(
                        LlmCallLogUtils.nextNumber(),
                        kind,
                        status,
                        provider,
                        delegate.getOptions(),
                        prompt,
                        answer.get(),
                        elapsed,
                        error)));
    }

    private static LlmCallLogUtils.Answer answerOf(ChatResponse response) {
        var text = new StringBuilder();
        var reasoning = new StringBuilder();
        var toolCalls = new ArrayList<AssistantMessage.ToolCall>();
        collect(response, text, reasoning, toolCalls);
        return new LlmCallLogUtils.Answer(
                ChatUsageUtils.replyOf(response), text.toString(), reasoning.toString(), toolCalls);
    }

    private static void collect(
            ChatResponse response,
            StringBuilder text,
            StringBuilder reasoning,
            List<AssistantMessage.ToolCall> toolCalls) {
        if (response == null) {
            return;
        }
        for (Generation generation : response.getResults()) {
            var message = generation.getOutput();
            if (message == null) {
                continue;
            }
            if (message.getText() != null) {
                text.append(message.getText());
            }
            message.getReasoning().stream()
                    .map(ReasoningPart::text)
                    .filter(Objects::nonNull)
                    .forEach(reasoning::append);
            toolCalls.addAll(message.getToolCalls());
        }
    }

    private static ChatReply merge(ChatReply earlier, ChatReply latest) {
        return new ChatReply(
                        null,
                        latest.inputTokens() != null ? latest.inputTokens() : earlier.inputTokens(),
                        latest.cacheReadTokens() != null ? latest.cacheReadTokens() : earlier.cacheReadTokens(),
                        latest.outputTokens() != null ? latest.outputTokens() : earlier.outputTokens(),
                        latest.thinkingTokens() != null ? latest.thinkingTokens() : earlier.thinkingTokens(),
                        latest.costUsd() != null ? latest.costUsd() : earlier.costUsd())
                .withDetails(latest.finishReason() != null ? latest.finishReason() : earlier.finishReason(), null);
    }

    private final class StreamState {
        private final Prompt prompt;
        private final long start;
        private final StringBuilder text = new StringBuilder();
        private final StringBuilder reasoning = new StringBuilder();
        private final List<AssistantMessage.ToolCall> toolCalls = new ArrayList<>();
        private ChatReply usage = ChatReply.withoutUsage(null);
        private boolean logged;

        private StreamState(Prompt prompt, long start) {
            this.prompt = prompt;
            this.start = start;
        }

        private synchronized void accept(ChatResponse response) {
            try {
                collect(response, text, reasoning, toolCalls);
                usage = merge(usage, ChatUsageUtils.replyOf(response));
            } catch (RuntimeException e) {
                LOGGER.warn("Could not read a chunk of the LLM stream for the call log: {}", e.toString());
            }
        }

        private synchronized void failed(Throwable error) {
            if (error instanceof ChatModelFailure failure) {
                accept(failure.partial());
                finish(LlmCallLogUtils.Status.FAILED, failure.original());
            } else {
                finish(LlmCallLogUtils.Status.FAILED, error);
            }
        }

        private synchronized void finish(LlmCallLogUtils.Status status, Throwable error) {
            if (logged) {
                return;
            }
            logged = true;
            log(
                    "stream",
                    status,
                    prompt,
                    () -> new LlmCallLogUtils.Answer(usage, text.toString(), reasoning.toString(), toolCalls),
                    start,
                    error);
        }
    }
}
