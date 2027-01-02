package tungnn.tutor.java.ai.log;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.deepseek.DeepSeekChatOptions;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.openai.OpenAiChatOptions;
import tungnn.tutor.java.ai.advisor.usage.ChatReply;
import tungnn.tutor.java.ai.model.ClaudeCliChatOptions;
import tungnn.tutor.java.ai.model.TextChatModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;
import tungnn.tutor.java.claude.cli.ClaudeCliSkillRequest;

public final class LlmCallLogUtils {

    public static final String LOGGER_NAME = "tungnn.tutor.java.ai.llm.calls";

    private static final Logger CALLS = LoggerFactory.getLogger(LOGGER_NAME);
    private static final Logger LOGGER = LoggerFactory.getLogger(LlmCallLogUtils.class);
    private static final AtomicLong NUMBER = new AtomicLong();
    private static final String NOT_AVAILABLE = "n/a";

    private LlmCallLogUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static ChatModel wrap(ChatModel model, LlmProvider provider) {
        // TextChatModel adapts a chat that already logs its own calls
        if (model instanceof LlmCallLoggingChatModel || model instanceof TextChatModel) {
            return model;
        }
        return new LlmCallLoggingChatModel(model, provider, record -> CALLS.info("{}", record), CALLS::isInfoEnabled);
    }

    public static void logSkill(
            ClaudeCliSkillRequest request,
            String model,
            String effort,
            ClaudeCliResult result,
            Duration elapsed,
            Throwable error) {
        if (CALLS.isInfoEnabled()) {
            write(
                    record -> CALLS.info("{}", record),
                    () -> formatSkill(nextNumber(), request, model, effort, result, elapsed, error));
        }
    }

    public static String formatSkill(
            long number,
            ClaudeCliSkillRequest request,
            String model,
            String effort,
            ClaudeCliResult result,
            Duration elapsed,
            Throwable error) {
        var out = new StringBuilder();
        header(out, number, "skill", error == null ? Status.OK : Status.FAILED);
        line(out, "skill", request.skill());
        line(out, "provider", LlmProvider.CLAUDE_CLI.cliName());
        line(out, "model", model);
        line(out, "effort", effort);
        line(out, "workDir", path(request.workDir()));
        line(out, "elapsed", elapsed.toMillis() + " ms");
        if (result == null) {
            line(out, "tokens", NOT_AVAILABLE);
            line(out, "cost", NOT_AVAILABLE);
            line(out, "permissionDenials", NOT_AVAILABLE);
        } else {
            tokens(
                    out,
                    result.inputTokens() + result.cacheReadTokens() + result.cacheCreationTokens(),
                    result.cacheReadTokens(),
                    result.outputTokens(),
                    result.thinkingTokens());
            line(out, "cost", cost(result.costUsd()));
            line(out, "permissionDenials", result.permissionDenials());
            line(out, "finish", result.stopReason());
        }
        error(out, error);
        section(out, "system", request.appendSystemPrompt());
        section(out, "user", request.prompt());
        section(out, "reply", result == null ? null : result.text());
        footer(out, number);
        return out.toString();
    }

    static String formatChat(ChatCall call) {
        var out = new StringBuilder();
        var prompt = call.prompt();
        var options = prompt.getOptions();
        var defaults = call.defaults();
        header(out, call.number(), call.kind(), call.status());
        line(out, "provider", call.provider().cliName());
        line(out, "model", option(options, defaults, ChatOptions::getModel));
        line(
                out,
                "options",
                "temperature %s, maxTokens %s, effort %s"
                        .formatted(
                                orNotAvailable(option(options, defaults, ChatOptions::getTemperature)),
                                orNotAvailable(option(options, defaults, ChatOptions::getMaxTokens)),
                                orNotAvailable(option(options, defaults, LlmCallLogUtils::effortOf))));
        line(out, "tools", toolNames(options));
        line(out, "messages", messageCounts(prompt.getInstructions()));
        line(out, "elapsed", call.elapsed().toMillis() + " ms");
        var answer = call.answer();
        var usage = answer.usage();
        tokens(out, usage.inputTokens(), usage.cacheReadTokens(), usage.outputTokens(), usage.thinkingTokens());
        line(out, "cost", cost(usage.costUsd()));
        line(out, "finish", orNotAvailable(usage.finishReason()));
        error(out, call.error());
        for (var message : prompt.getInstructions()) {
            message(out, message);
        }
        if (answer.reasoning() != null && !answer.reasoning().isEmpty()) {
            section(out, "reasoning", answer.reasoning());
        }
        section(out, "reply", answer.text());
        toolCalls(out, answer.toolCalls());
        footer(out, call.number());
        return out.toString();
    }

    static long nextNumber() {
        return NUMBER.incrementAndGet();
    }

    static void write(Consumer<String> sink, Supplier<String> record) {
        try {
            sink.accept(record.get());
        } catch (RuntimeException e) {
            LOGGER.warn("Could not log the LLM call: {}", e.toString());
        }
    }

    enum Status {
        OK,
        FAILED,
        CANCELLED
    }

    record Answer(ChatReply usage, String text, String reasoning, List<AssistantMessage.ToolCall> toolCalls) {}

    record ChatCall(
            long number,
            String kind,
            Status status,
            LlmProvider provider,
            ChatOptions defaults,
            Prompt prompt,
            Answer answer,
            Duration elapsed,
            Throwable error) {}

    private static void header(StringBuilder out, long number, String kind, Status status) {
        out.append("LLM call #")
                .append(number)
                .append(' ')
                .append(kind)
                .append(' ')
                .append(status)
                .append('\n');
    }

    private static void footer(StringBuilder out, long number) {
        out.append("===== end of LLM call #").append(number).append(" =====");
    }

    private static void line(StringBuilder out, String name, Object value) {
        out.append(name).append(": ").append(orNotAvailable(value)).append('\n');
    }

    private static void section(StringBuilder out, String title, String content) {
        out.append("===== ").append(title).append(" =====\n");
        if (content != null && !content.isEmpty()) {
            out.append(content).append('\n');
        }
    }

    private static void message(StringBuilder out, Message message) {
        var type = message.getMessageType();
        section(out, type.name().toLowerCase(Locale.ROOT), message.getText());
        if (message instanceof UserMessage user) {
            user.getMedia()
                    .forEach(media ->
                            out.append("[media ").append(media.getMimeType()).append("]\n"));
        }
        if (message instanceof AssistantMessage assistant) {
            toolCalls(out, assistant.getToolCalls());
        }
        if (message instanceof ToolResponseMessage tool) {
            tool.getResponses()
                    .forEach(response -> out.append("[tool result ")
                            .append(response.name())
                            .append(' ')
                            .append(response.id())
                            .append("]\n")
                            .append(response.responseData())
                            .append('\n'));
        }
    }

    private static void toolCalls(StringBuilder out, List<AssistantMessage.ToolCall> calls) {
        for (var call : calls) {
            out.append("[tool call ")
                    .append(call.name())
                    .append(' ')
                    .append(call.id())
                    .append("]\n")
                    .append(call.arguments())
                    .append('\n');
        }
    }

    private static void tokens(StringBuilder out, Long input, Long cacheRead, Long output, Long thinking) {
        line(
                out,
                "tokens",
                "input %s, cacheRead %s, output %s, thinking %s"
                        .formatted(
                                orNotAvailable(input),
                                orNotAvailable(cacheRead),
                                orNotAvailable(output),
                                orNotAvailable(thinking)));
    }

    private static void error(StringBuilder out, Throwable error) {
        if (error != null) {
            line(out, "error", error.getClass().getName() + ": " + error.getMessage());
        }
    }

    private static String path(Path path) {
        return path.toAbsolutePath().toString();
    }

    private static String cost(Double costUsd) {
        return costUsd == null ? NOT_AVAILABLE : "$" + String.format(Locale.ROOT, "%.6f", costUsd);
    }

    private static Object orNotAvailable(Object value) {
        return Objects.requireNonNullElse(value, NOT_AVAILABLE);
    }

    private static <T> T option(ChatOptions options, ChatOptions defaults, Function<ChatOptions, T> getter) {
        var value = options == null ? null : getter.apply(options);
        return value != null || defaults == null ? value : getter.apply(defaults);
    }

    // options carry API keys and headers, so only named fields are read and never the object itself
    private static String effortOf(ChatOptions options) {
        return switch (options) {
            case ClaudeCliChatOptions cli -> cli.getEffort();
            case AnthropicChatOptions anthropic ->
                anthropic.getOutputConfig() == null
                        ? null
                        : anthropic
                                .getOutputConfig()
                                .effort()
                                .map(effort -> effort.asString())
                                .orElse(null);
            case OpenAiChatOptions openAi -> openAi.getReasoningEffort();
            case GoogleGenAiChatOptions google -> lowerCaseName(google.getThinkingLevel());
            case DeepSeekChatOptions deepSeek -> lowerCaseName(deepSeek.getReasoningEffort());
            default -> null;
        };
    }

    private static String lowerCaseName(Enum<?> value) {
        return value == null ? null : value.name().toLowerCase(Locale.ROOT);
    }

    private static String toolNames(ChatOptions options) {
        var names = new ArrayList<String>();
        if (options instanceof ToolCallingChatOptions tooling && tooling.getToolCallbacks() != null) {
            tooling.getToolCallbacks()
                    .forEach(tool -> names.add(tool.getToolDefinition().name()));
        }
        return names.isEmpty() ? "none" : String.join(", ", names);
    }

    private static String messageCounts(List<Message> messages) {
        var counts = List.of(MessageType.SYSTEM, MessageType.USER, MessageType.ASSISTANT, MessageType.TOOL).stream()
                .map(type -> type.name().toLowerCase(Locale.ROOT) + " "
                        + messages.stream()
                                .filter(message -> message.getMessageType() == type)
                                .count())
                .collect(Collectors.joining(", "));
        return messages.size() + " (" + counts + ")";
    }
}
