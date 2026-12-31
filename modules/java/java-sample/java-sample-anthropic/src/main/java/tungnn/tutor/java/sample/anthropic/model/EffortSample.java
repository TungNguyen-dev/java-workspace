package tungnn.tutor.java.sample.anthropic.model;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class EffortSample {

    private static final List<OutputConfig.Effort> LEVELS =
            List.of(OutputConfig.Effort.LOW, OutputConfig.Effort.MEDIUM, OutputConfig.Effort.HIGH);

    private EffortSample() {}

    public static Map<OutputConfig.Effort, Message> compare(AnthropicClient client, String prompt) {
        var responses = new LinkedHashMap<OutputConfig.Effort, Message>();
        for (var effort : LEVELS) {
            // thinking is always on for this model and counts towards maxTokens; effort is the control
            var params = MessageCreateParams.builder()
                    .model(AnthropicSampleUtils.DEFAULT_MODEL)
                    .maxTokens(2048)
                    .outputConfig(OutputConfig.builder().effort(effort).build())
                    .addUserMessage(prompt)
                    .build();
            responses.put(effort, client.messages().create(params));
        }
        return responses;
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        compare(client, "A train leaves at 09:40 and arrives at 13:05. How long is the trip?")
                .forEach((effort, message) -> {
                    System.out.println("Effort " + effort + ": " + AnthropicSampleUtils.text(message));
                    AnthropicSampleUtils.print(message.usage());
                });
        client.close();
    }
}
