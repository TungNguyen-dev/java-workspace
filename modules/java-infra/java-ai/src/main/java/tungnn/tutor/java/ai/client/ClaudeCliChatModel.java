package tungnn.tutor.java.ai.client;

import java.util.List;
import java.util.Objects;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;
import tungnn.tutor.java.ai.chat.ChatReply;
import tungnn.tutor.java.ai.chat.MeteredChatException;
import tungnn.tutor.java.ai.util.ChatUsageUtils;
import tungnn.tutor.java.ai.util.ClaudeCliPromptUtils;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliRequest;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliUtils;

public final class ClaudeCliChatModel implements ChatModel {

    private final ClaudeCliOptions options;

    public ClaudeCliChatModel(ClaudeCliOptions options) {
        this.options = Objects.requireNonNull(options, "options must not be null");
    }

    public ClaudeCliOptions options() {
        return options;
    }

    @Override
    public ChatOptions getOptions() {
        return ClaudeCliChatOptions.builder()
                .model(options.model())
                .effort(options.effort())
                .timeout(options.timeout())
                .build();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        var tools = toolsOf(prompt);
        var resolved = resolve(prompt);
        try {
            return toResponse(ClaudeCliUtils.ask(request(prompt, tools), resolved), !tools.isEmpty(), true);
        } catch (ClaudeCliFailure e) {
            throw new MeteredChatException(e, replyOf(e.partialResult()));
        }
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        var tools = toolsOf(prompt);
        if (!tools.isEmpty()) {
            // tool calls arrive as one structured document, so there is nothing to show before it is complete
            return Flux.defer(() -> Flux.just(call(prompt))).subscribeOn(Schedulers.boundedElastic());
        }
        return Flux.<ChatResponse>create(sink -> {
                    var runner = Thread.ofVirtual().unstarted(() -> {
                        try {
                            var result = ClaudeCliUtils.stream(
                                    request(prompt, tools), resolve(prompt), text -> sink.next(chunk(text)));
                            sink.next(toResponse(result, false, false));
                            sink.complete();
                        } catch (ClaudeCliFailure e) {
                            sink.error(new MeteredChatException(e, replyOf(e.partialResult())));
                        } catch (RuntimeException e) {
                            sink.error(e);
                        }
                    });
                    sink.onDispose(runner::interrupt);
                    runner.start();
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    private ClaudeCliOptions resolve(Prompt prompt) {
        var resolved = options;
        if (prompt.getOptions() != null) {
            resolved = resolved.withModel(prompt.getOptions().getModel());
            if (prompt.getOptions() instanceof ClaudeCliChatOptions cli) {
                resolved = resolved.withEffort(cli.getEffort());
                if (cli.getTimeout() != null) {
                    resolved = resolved.withTimeout(cli.getTimeout());
                }
            }
        }
        return resolved;
    }

    private static List<ToolDefinition> toolsOf(Prompt prompt) {
        if (prompt.getOptions() instanceof ToolCallingChatOptions tooling && tooling.getToolCallbacks() != null) {
            return tooling.getToolCallbacks().stream().map(ToolCallback::getToolDefinition).toList();
        }
        return List.of();
    }

    private static ClaudeCliRequest request(Prompt prompt, List<ToolDefinition> tools) {
        var system = new StringBuilder();
        for (Message message : prompt.getInstructions()) {
            if (message instanceof SystemMessage m) {
                append(system, m.getText());
            }
        }
        String schema = null;
        if (!tools.isEmpty()) {
            append(system, ClaudeCliPromptUtils.toolInstructions(tools));
            schema = ClaudeCliPromptUtils.toolSchema(tools);
        }
        var user = ClaudeCliPromptUtils.transcript(prompt.getInstructions());
        return new ClaudeCliRequest(system.isEmpty() ? null : system.toString(), user, schema);
    }

    private static void append(StringBuilder target, String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        if (!target.isEmpty()) {
            target.append("\n\n");
        }
        target.append(text);
    }

    private static ChatReply replyOf(ClaudeCliResult result) {
        if (result == null) {
            return ChatReply.withoutUsage(null);
        }
        return new ChatReply(
                result.text(),
                result.inputTokens() + result.cacheReadTokens() + result.cacheCreationTokens(),
                result.cacheReadTokens(),
                result.outputTokens(),
                result.thinkingTokens(),
                result.costUsd());
    }

    private static ChatResponse chunk(String text) {
        return ChatResponse.builder()
                .generations(List.of(new Generation(new org.springframework.ai.chat.messages.AssistantMessage(text))))
                .build();
    }

    private static ChatResponse toResponse(ClaudeCliResult result, boolean withTools, boolean withText) {
        var usage = new DefaultUsage(
                (int) (result.inputTokens() + result.cacheReadTokens() + result.cacheCreationTokens()),
                (int) result.outputTokens());
        var metadata = ChatResponseMetadata.builder()
                .usage(usage)
                .keyValue(ChatUsageUtils.META_THINKING_TOKENS, result.thinkingTokens())
                .keyValue(ChatUsageUtils.META_CACHE_READ_TOKENS, result.cacheReadTokens());
        if (result.costUsd() != null) {
            metadata.keyValue(ChatUsageUtils.META_COST_USD, result.costUsd());
        }
        // the streamed deltas already carried the text, so the closing response only reports usage and finish reason
        var output = withText ? ClaudeCliPromptUtils.toAssistantMessage(result, withTools) : new AssistantMessage("");
        var finish = ChatGenerationMetadata.builder()
                .finishReason(finishReasonOf(result, output.hasToolCalls()))
                .build();
        return ChatResponse.builder()
                .generations(List.of(new Generation(output, finish)))
                .metadata(metadata.build())
                .build();
    }

    private static String finishReasonOf(ClaudeCliResult result, boolean hasToolCalls) {
        if (hasToolCalls) {
            return "tool_calls";
        }
        // the CLI reports "tool_use" for every structured-output reply, including the final answer
        return "tool_use".equals(result.stopReason()) ? "end_turn" : result.stopReason();
    }
}
