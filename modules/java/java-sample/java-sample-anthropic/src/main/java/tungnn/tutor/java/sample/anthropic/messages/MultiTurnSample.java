package tungnn.tutor.java.sample.anthropic.messages;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.OutputConfig;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class MultiTurnSample {

    private MultiTurnSample() {}

    public static Message send(AnthropicClient client, List<MessageParam> history, String prompt) {
        var userTurn = MessageParam.ofUser(prompt);
        var messages = new ArrayList<>(history);
        messages.add(userTurn);

        var response = client.messages()
                .create(MessageCreateParams.builder()
                        .model(AnthropicSampleUtils.DEFAULT_MODEL)
                        .maxTokens(1024)
                        .outputConfig(OutputConfig.builder()
                                .effort(OutputConfig.Effort.LOW)
                                .build())
                        .messages(messages)
                        .build());

        // the API is stateless: replay every turn unchanged, thinking blocks included, and only append
        history.add(userTurn);
        history.add(response.toParam());
        return response;
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var history = new ArrayList<MessageParam>();
        for (var prompt : List.of("My favourite number is 42.", "What is my favourite number?")) {
            var response = send(client, history, prompt);
            System.out.println("User: " + prompt);
            System.out.println("Claude: " + AnthropicSampleUtils.text(response));
            AnthropicSampleUtils.print(response.usage());
        }
        client.close();
    }
}
