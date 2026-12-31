package tungnn.tutor.java.sample.anthropic.prompt;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCountTokensParams;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class ContextWindowSample {

    // the prefix check on replayed thinking blocks covers the system prompt, so every request sends this one
    static final String SYSTEM = "You help plan a software release. Keep answers short.";

    private ContextWindowSample() {}

    public static long countTokens(AnthropicClient client, List<MessageParam> messages) {
        var params = MessageCountTokensParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .system(SYSTEM)
                .messages(messages)
                .build();
        return client.messages().countTokens(params).inputTokens();
    }

    public static Message ask(AnthropicClient client, List<MessageParam> history, String prompt, long tokenBudget) {
        var messages = new ArrayList<>(history);
        messages.add(MessageParam.ofUser(prompt));
        if (!history.isEmpty() && countTokens(client, messages) > tokenBudget) {
            // a new conversation that carries only the summary: no old thinking block is replayed, so none can fail
            var summary = summarize(client, history);
            messages = new ArrayList<>();
            messages.add(MessageParam.ofUser("<summary>\n" + summary + "\n</summary>\n\n" + prompt));
        }

        var response = create(client, messages);
        // an incomplete or refused turn is not recorded, so the history stays replayable
        if (response.stopReason().filter(StopReason.END_TURN::equals).isPresent()) {
            messages.add(response.toParam());
            history.clear();
            history.addAll(messages);
        }
        return response;
    }

    public static String summarize(AnthropicClient client, List<MessageParam> history) {
        var messages = new ArrayList<>(history);
        messages.add(MessageParam.ofUser(
                "Summarise this conversation for a colleague who takes over: decisions, open questions, facts."));
        var response = create(client, messages);
        if (response.stopReason().filter(StopReason.END_TURN::equals).isEmpty()) {
            // replacing the history with a partial summary would lose information for good
            throw new IllegalStateException("Summary is incomplete, stop reason: "
                    + response.stopReason().orElse(null));
        }
        return AnthropicSampleUtils.text(response);
    }

    public static List<MessageParam> trim(List<MessageParam> history, int keepExchanges) {
        if (keepExchanges < 1) {
            throw new IllegalArgumentException("At least one exchange must be kept");
        }
        var start = history.size();
        for (var kept = 0; kept < keepExchanges && start > 0; ) {
            var message = history.get(--start);
            // cut only before a typed prompt, never between a tool_use and its tool_result
            if (message.isUser() && message.asUser().content().isString()) {
                kept++;
            }
        }
        var tail = history.subList(start, history.size());
        if (start == 0) {
            return new ArrayList<>(tail);
        }
        // turns before the kept ones are gone, so the kept thinking would fail the prefix check
        return new ArrayList<>(
                tail.stream().map(ContextWindowSample::withoutThinking).toList());
    }

    private static MessageParam withoutThinking(MessageParam message) {
        if (!message.isAssistant() || message.asAssistant().content().isString()) {
            return message;
        }
        List<ContentBlockParam> blocks = message.asAssistant().content().asContentBlockParams().stream()
                .filter(block -> !block.isThinking() && !block.isRedactedThinking())
                .toList();
        return MessageParam.ofAssistantOfContentBlockParams(blocks);
    }

    private static Message create(AnthropicClient client, List<MessageParam> messages) {
        return client.messages()
                .create(MessageCreateParams.builder()
                        .model(AnthropicSampleUtils.DEFAULT_MODEL)
                        .maxTokens(1024)
                        .outputConfig(OutputConfig.builder()
                                .effort(OutputConfig.Effort.LOW)
                                .build())
                        .system(SYSTEM)
                        .messages(messages)
                        .build());
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var history = new ArrayList<MessageParam>();
        // a tiny budget so that the second question already triggers a summary
        for (var prompt : List.of("We ship on Friday.", "What is left to decide?")) {
            var response = ask(client, history, prompt, 50);
            System.out.println("Claude: " + AnthropicSampleUtils.text(response));
            AnthropicSampleUtils.print(response.usage());
        }
        System.out.println("Messages after trimming: " + trim(history, 1).size());
        client.close();
    }
}
