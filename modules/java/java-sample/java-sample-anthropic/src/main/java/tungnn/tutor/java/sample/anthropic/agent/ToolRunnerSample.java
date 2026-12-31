package tungnn.tutor.java.sample.anthropic.agent;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.ToolRunnerCreateParams;
import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class ToolRunnerSample {

    // the SDK builds the tool name and input schema from the class and its fields
    @JsonClassDescription("Add two integers")
    public static final class AddNumbers implements Supplier<String> {
        @JsonPropertyDescription("First addend")
        public long first;

        @JsonPropertyDescription("Second addend")
        public long second;

        @Override
        public String get() {
            return String.valueOf(Math.addExact(first, second));
        }
    }

    private ToolRunnerSample() {}

    public static List<BetaMessage> run(AnthropicClient client, String prompt, int maxIterations) {
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .outputConfig(BetaOutputConfig.builder()
                        .effort(BetaOutputConfig.Effort.LOW)
                        .build())
                .addTool(AddNumbers.class)
                .addUserMessage(prompt)
                .build();
        var runner = client.beta()
                .messages()
                .toolRunner(ToolRunnerCreateParams.builder()
                        .initialMessageParams(params)
                        .maxIterations(maxIterations)
                        // the Java runner uses a message thread (beta, not ZDR eligible) unless told otherwise
                        .thread(false)
                        .build());

        var messages = new ArrayList<BetaMessage>();
        for (var message : runner) {
            messages.add(message);
        }
        return messages;
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var messages = run(client, "Use the tool to add 1234567 and 7654321.", 3);
        // the runner also stops at maxIterations, so check the stop reason of the last message
        var last = messages.getLast();
        System.out.println("Stop reason: " + last.stopReason().orElse(null));
        System.out.println(last.content().stream()
                .flatMap(block -> block.text().stream())
                .map(block -> block.text())
                .collect(Collectors.joining()));
        client.close();
    }
}
