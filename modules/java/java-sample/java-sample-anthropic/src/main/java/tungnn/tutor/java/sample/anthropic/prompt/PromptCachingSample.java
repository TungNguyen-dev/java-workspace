package tungnn.tutor.java.sample.anthropic.prompt;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.TextBlockParam;
import com.anthropic.models.messages.Usage;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class PromptCachingSample {

    public enum CacheOutcome {
        READ,
        WRITTEN,
        NOT_CACHED
    }

    private PromptCachingSample() {}

    public static Message ask(AnthropicClient client, String manual, List<MessageParam> history, String question) {
        // anything that changes (date, user, request id) belongs after the breakpoint, never in the system prompt
        var userTurn = MessageParam.ofUser("Today is " + LocalDate.now() + ".\n" + question);
        var messages = new ArrayList<>(history);
        messages.add(userTurn);

        var response = client.messages()
                .create(MessageCreateParams.builder()
                        .model(AnthropicSampleUtils.DEFAULT_MODEL)
                        .maxTokens(1024)
                        .outputConfig(OutputConfig.builder()
                                .effort(OutputConfig.Effort.LOW)
                                .build())
                        // explicit breakpoint: the manual is shared by every conversation
                        .systemOfTextBlockParams(List.of(TextBlockParam.builder()
                                .text(manual)
                                .cacheControl(CacheControlEphemeral.builder().build())
                                .build()))
                        // automatic breakpoint: moves to the end of this conversation on every turn
                        .cacheControl(CacheControlEphemeral.builder().build())
                        .messages(messages)
                        .build());

        history.add(userTurn);
        history.add(response.toParam());
        return response;
    }

    public static CacheOutcome outcome(Usage usage) {
        if (usage.cacheReadInputTokens().orElse(0L) > 0) {
            return CacheOutcome.READ;
        }
        if (usage.cacheCreationInputTokens().orElse(0L) > 0) {
            return CacheOutcome.WRITTEN;
        }
        // no error is raised for a prefix below the minimum length, so the usage fields are the only signal
        return CacheOutcome.NOT_CACHED;
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        // long enough to pass the minimum cacheable prefix (512 tokens on this model)
        var manual = "You answer questions about the build. " + "Run the formatter before every commit. ".repeat(100);
        var history = new ArrayList<MessageParam>();
        for (var question : List.of("When should I format?", "Why before the commit?")) {
            var response = ask(client, manual, history, question);
            System.out.println(AnthropicSampleUtils.text(response));
            System.out.println("Cache: " + outcome(response.usage()));
            AnthropicSampleUtils.print(response.usage());
        }
        client.close();
    }
}
