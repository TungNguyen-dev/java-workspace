package tungnn.tutor.java.sample.anthropic.messages;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class BasicMessageSample {

    private BasicMessageSample() {}

    public static Message ask(AnthropicClient client, String prompt) {
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .system("Answer in one short paragraph.")
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .addUserMessage(prompt)
                .build();
        return client.messages().create(params);
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var message = ask(client, "What is a Java record?");
        System.out.println(AnthropicSampleUtils.text(message));
        System.out.println("Stop reason: " + message.stopReason().orElse(null));
        AnthropicSampleUtils.print(message.usage());
        client.close();
    }
}
