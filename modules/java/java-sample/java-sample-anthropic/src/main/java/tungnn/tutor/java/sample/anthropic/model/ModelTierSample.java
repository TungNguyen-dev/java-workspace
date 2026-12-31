package tungnn.tutor.java.sample.anthropic.model;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class ModelTierSample {

    public static final List<String> MODELS =
            List.of(AnthropicSampleUtils.DEFAULT_MODEL, "claude-sonnet-5-6", "claude-haiku-5-5");

    private ModelTierSample() {}

    public static Message ask(AnthropicClient client, String model, String prompt) {
        var params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(1024)
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .addUserMessage(prompt)
                .build();
        return client.messages().create(params);
    }

    public static Map<String, Message> compare(AnthropicClient client, String prompt) {
        var responses = new LinkedHashMap<String, Message>();
        MODELS.forEach(model -> responses.put(model, ask(client, model, prompt)));
        return responses;
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var prompt = "Classify the sentiment of 'The build is green at last' as positive or negative.";
        for (var model : MODELS) {
            var start = Instant.now();
            var message = ask(client, model, prompt);
            System.out.println(
                    model + " (" + Duration.between(start, Instant.now()).toMillis() + " ms): "
                            + AnthropicSampleUtils.text(message));
            AnthropicSampleUtils.print(message.usage());
        }
        client.close();
    }
}
