package tungnn.tutor.java.ai.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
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
import tungnn.tutor.java.ai.chat.ChatUsageUtils;
import tungnn.tutor.java.ai.chat.MeteredChatException;
import tungnn.tutor.java.claude.cli.ClaudeCliFailure;
import tungnn.tutor.java.claude.cli.ClaudeCliOptions;
import tungnn.tutor.java.claude.cli.ClaudeCliRequest;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliChat;

public final class ClaudeCliChatModel implements ChatModel {

    private static final String PROP_ROUND = "claudeCliRound";

    private final ClaudeCliOptions options;
    private final Integer maxToolRounds;

    public ClaudeCliChatModel(ClaudeCliOptions options) {
        this(options, null);
    }

    public ClaudeCliChatModel(ClaudeCliOptions options, Integer maxToolRounds) {
        this.options = Objects.requireNonNull(options, "options must not be null");
        if (maxToolRounds != null && maxToolRounds < 1) {
            throw new IllegalArgumentException("maxToolRounds must be positive");
        }
        this.maxToolRounds = maxToolRounds;
    }

    public Integer maxToolRounds() {
        return maxToolRounds;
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
                .maxToolRounds(maxToolRounds)
                .build();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        var tools = toolsOf(prompt);
        var resolved = resolve(prompt);
        var earlier = earlierRounds(prompt);
        try {
            var result = ClaudeCliChat.ask(request(prompt, tools), resolved);
            var response = toResponse(result, earlier, !tools.isEmpty(), true);
            checkToolRounds(prompt, response, result, earlier);
            return response;
        } catch (ClaudeCliFailure e) {
            // the tool loop drops its accumulated usage on failure, so the earlier rounds are reported here
            var spent = earlier == null ? e.partialResult() : add(e.partialResult(), earlier);
            throw new MeteredChatException(e, ChatReply.ofClaudeCli(spent));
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
                            var result = ClaudeCliChat.stream(
                                    request(prompt, tools), resolve(prompt), text -> sink.next(chunk(text)));
                            sink.next(toResponse(result, null, false, false));
                            sink.complete();
                        } catch (ClaudeCliFailure e) {
                            sink.error(new MeteredChatException(e, ChatReply.ofClaudeCli(e.partialResult())));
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

    // Spring AI's tool loop has no round limit of its own, so the model stops it by refusing to hand out more calls
    private void checkToolRounds(
            Prompt prompt, ChatResponse response, ClaudeCliResult result, ClaudeCliResult earlier) {
        var limit = maxToolRoundsOf(prompt);
        if (limit == null || !response.hasToolCalls()) {
            return;
        }
        var round = countEarlierRounds(prompt) + 1;
        if (round > limit) {
            throw new MeteredChatException(
                    new ToolRoundLimitException("Claude CLI tool loop exceeded " + limit + " rounds"),
                    ChatReply.ofClaudeCli(add(result, earlier)));
        }
    }

    private Integer maxToolRoundsOf(Prompt prompt) {
        if (prompt.getOptions() instanceof ClaudeCliChatOptions cli && cli.getMaxToolRounds() != null) {
            return cli.getMaxToolRounds();
        }
        return maxToolRounds;
    }

    private static List<ToolDefinition> toolsOf(Prompt prompt) {
        if (prompt.getOptions() instanceof ToolCallingChatOptions tooling && tooling.getToolCallbacks() != null) {
            return tooling.getToolCallbacks().stream()
                    .map(ToolCallback::getToolDefinition)
                    .toList();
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

    private static ChatResponse chunk(String text) {
        return ChatResponse.builder()
                .generations(List.of(new Generation(new org.springframework.ai.chat.messages.AssistantMessage(text))))
                .build();
    }

    private static ClaudeCliResult earlierRounds(Prompt prompt) {
        var messages = prompt.getInstructions();
        ClaudeCliResult total = null;
        // only the rounds after the latest user message belong to the running tool loop
        for (int i = messages.size() - 1; i >= 0 && !(messages.get(i) instanceof UserMessage); i--) {
            if (messages.get(i) instanceof AssistantMessage message
                    && message.getMetadata().get(PROP_ROUND) instanceof Map<?, ?> round) {
                total = add(fromProperties(round), total);
            }
        }
        return total;
    }

    private static int countEarlierRounds(Prompt prompt) {
        var messages = prompt.getInstructions();
        var count = 0;
        for (int i = messages.size() - 1; i >= 0 && !(messages.get(i) instanceof UserMessage); i--) {
            if (messages.get(i) instanceof AssistantMessage message
                    && message.getMetadata().get(PROP_ROUND) instanceof Map<?, ?>) {
                count++;
            }
        }
        return count;
    }

    private static Map<String, Object> toProperties(ClaudeCliResult result) {
        var round = new HashMap<String, Object>();
        round.put("costUsd", result.costUsd());
        round.put("inputTokens", result.inputTokens());
        round.put("outputTokens", result.outputTokens());
        round.put("thinkingTokens", result.thinkingTokens());
        round.put("cacheReadTokens", result.cacheReadTokens());
        round.put("cacheCreationTokens", result.cacheCreationTokens());
        return round;
    }

    private static ClaudeCliResult fromProperties(Map<?, ?> round) {
        return new ClaudeCliResult(
                null,
                null,
                round.get("costUsd") instanceof Number cost ? cost.doubleValue() : null,
                count(round, "inputTokens"),
                count(round, "outputTokens"),
                count(round, "thinkingTokens"),
                count(round, "cacheReadTokens"),
                count(round, "cacheCreationTokens"),
                0,
                null);
    }

    private static long count(Map<?, ?> round, String key) {
        return round.get(key) instanceof Number value ? value.longValue() : 0L;
    }

    private static ClaudeCliResult add(ClaudeCliResult latest, ClaudeCliResult earlier) {
        if (latest == null || earlier == null) {
            return latest == null ? earlier : latest;
        }
        var cost = latest.costUsd() == null ? earlier.costUsd() : latest.costUsd();
        if (latest.costUsd() != null && earlier.costUsd() != null) {
            cost = Double.valueOf(latest.costUsd() + earlier.costUsd());
        }
        return new ClaudeCliResult(
                latest.text(),
                latest.stopReason(),
                cost,
                latest.inputTokens() + earlier.inputTokens(),
                latest.outputTokens() + earlier.outputTokens(),
                latest.thinkingTokens() + earlier.thinkingTokens(),
                latest.cacheReadTokens() + earlier.cacheReadTokens(),
                latest.cacheCreationTokens() + earlier.cacheCreationTokens(),
                latest.permissionDenials(),
                latest.structuredOutput());
    }

    private static ChatResponse toResponse(
            ClaudeCliResult result, ClaudeCliResult earlier, boolean withTools, boolean withText) {
        // the streamed deltas already carried the text, so the closing response only reports usage and finish reason
        var output = withText ? ClaudeCliPromptUtils.toAssistantMessage(result, withTools) : new AssistantMessage("");
        if (output.hasToolCalls()) {
            output = AssistantMessage.builder()
                    .content(output.getText())
                    .toolCalls(output.getToolCalls())
                    .properties(Map.of(PROP_ROUND, toProperties(result)))
                    .build();
        }
        // Spring AI sums the token usage of the tool rounds itself but keeps only the last round's extra metadata
        var totals = output.hasToolCalls() ? result : add(result, earlier);
        var usage = new DefaultUsage(
                (int) (result.inputTokens() + result.cacheReadTokens() + result.cacheCreationTokens()),
                (int) result.outputTokens());
        var metadata = ChatResponseMetadata.builder()
                .usage(usage)
                .keyValue(ChatUsageUtils.META_THINKING_TOKENS, totals.thinkingTokens())
                .keyValue(ChatUsageUtils.META_CACHE_READ_TOKENS, totals.cacheReadTokens());
        if (totals.costUsd() != null) {
            metadata.keyValue(ChatUsageUtils.META_COST_USD, totals.costUsd());
        }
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
