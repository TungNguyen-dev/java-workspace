package tungnn.tutor.java.sample.anthropic.messages;

import com.anthropic.client.AnthropicClient;
import com.anthropic.helpers.MessageAccumulator;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import java.util.function.Consumer;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class StreamingSample {

    private StreamingSample() {}

    public static Message stream(AnthropicClient client, String prompt, Consumer<String> onText) {
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .addUserMessage(prompt)
                .build();
        var accumulator = MessageAccumulator.create();
        try (var response = client.messages().createStreaming(params)) {
            response.stream()
                    .peek(accumulator::accumulate)
                    .flatMap(event -> event.contentBlockDelta().stream())
                    .flatMap(event -> event.delta().text().stream())
                    .forEach(delta -> onText.accept(delta.text()));
        }
        return accumulator.message();
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var message = stream(client, "Write a haiku about the JVM.", System.out::print);
        System.out.println();
        System.out.println("Stop reason: " + message.stopReason().orElse(null));
        AnthropicSampleUtils.print(message.usage());
        client.close();
    }
}
