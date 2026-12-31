package tungnn.tutor.java.sample.anthropic.tool;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.Tool;
import com.anthropic.models.messages.ToolChoiceAuto;
import com.anthropic.models.messages.ToolResultBlockParam;
import com.anthropic.models.messages.ToolUseBlock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.function.Function;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class ToolUseSample {

    private static final int MAX_ROUNDS = 5;

    private static final Map<String, String> WEATHER = Map.of("hanoi", "31 C, humid", "oslo", "-4 C, snow");

    private static final Map<String, String> TIME_ZONES = Map.of("hanoi", "UTC+7", "oslo", "UTC+1");

    private ToolUseSample() {}

    public static List<Tool> tools() {
        return List.of(
                strictTool(
                        "get_weather",
                        "Get the current weather of one city. Call it once per city.",
                        Map.of("city", Map.of("type", "string", "description", "City name, such as Hanoi")),
                        List.of("city")),
                strictTool(
                        "get_time_zone",
                        "Get the UTC offset of one city. It does not return the current time.",
                        Map.of("city", Map.of("type", "string", "description", "City name, such as Hanoi")),
                        List.of("city")));
    }

    public static Map<String, Function<Map<?, ?>, String>> handlers() {
        return Map.of(
                "get_weather", input -> lookUp(WEATHER, input),
                "get_time_zone", input -> lookUp(TIME_ZONES, input));
    }

    // strict guarantees the input matches the schema; it requires additionalProperties: false
    public static Tool strictTool(
            String name, String description, Map<String, Object> properties, List<String> required) {
        return Tool.builder()
                .name(name)
                .description(description)
                .strict(true)
                .inputSchema(Tool.InputSchema.builder()
                        .properties(JsonValue.from(properties))
                        .required(required)
                        .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                        .build())
                .build();
    }

    public static List<ContentBlockParam> runTools(
            Message response, Map<String, Function<Map<?, ?>, String>> handlers) {
        // the calls of one turn are independent, and every result must go back in the same user message
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var running = response.content().stream()
                    .flatMap((ContentBlock block) -> block.toolUse().stream())
                    .map(call -> CompletableFuture.supplyAsync(() -> run(call, handlers), executor))
                    .toList();
            return running.stream().map(CompletableFuture::join).toList();
        }
    }

    public static Message ask(AnthropicClient client, String prompt) {
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                // forced tool_choice (any, tool) is rejected while thinking is on
                .toolChoice(ToolChoiceAuto.builder().build())
                .addUserMessage(prompt);
        tools().forEach(params::addTool);

        var response = client.messages().create(params.build());
        for (int round = 0; round < MAX_ROUNDS && isToolUse(response); round++) {
            params.addMessage(response.toParam()).addUserMessageOfContentBlockParams(runTools(response, handlers()));
            response = client.messages().create(params.build());
        }
        return response;
    }

    private static boolean isToolUse(Message response) {
        return response.stopReason().filter(StopReason.TOOL_USE::equals).isPresent();
    }

    private static ContentBlockParam run(ToolUseBlock call, Map<String, Function<Map<?, ?>, String>> handlers) {
        var result = ToolResultBlockParam.builder().toolUseId(call.id());
        var handler = handlers.get(call.name());
        if (handler == null) {
            return ContentBlockParam.ofToolResult(
                    result.content("Unknown tool: " + call.name()).isError(true).build());
        }
        try {
            result.content(handler.apply(call._input().convert(Map.class)));
        } catch (RuntimeException e) {
            // report the failure to the model so that it can correct the call or explain it
            result.content("Tool failed: " + e.getMessage()).isError(true);
        }
        return ContentBlockParam.ofToolResult(result.build());
    }

    private static String lookUp(Map<String, String> data, Map<?, ?> input) {
        var city = String.valueOf(input.get("city"));
        var value = data.get(city.toLowerCase(Locale.ROOT));
        if (value == null) {
            throw new IllegalArgumentException("No data for " + city + ". Known cities: Hanoi, Oslo.");
        }
        return value;
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var response = ask(client, "Compare the weather and time zone of Hanoi and Oslo.");
        System.out.println(AnthropicSampleUtils.text(response));
        AnthropicSampleUtils.print(response.usage());
        client.close();
    }
}
