package tungnn.tutor.java.sample.anthropic.security;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.Tool;
import com.anthropic.models.messages.ToolResultBlockParam;
import com.anthropic.models.messages.ToolUseBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class GuardrailSample {

    public enum Role {
        VIEWER,
        SUPPORT
    }

    static final String LOOKUP = "lookup_order";
    static final String CANCEL = "cancel_order";

    private static final int MAX_TURNS = 5;
    private static final Pattern ORDER_ID = Pattern.compile("A-\\d{4}");

    private GuardrailSample() {}

    public static Message run(
            AnthropicClient client,
            Role role,
            String prompt,
            Predicate<String> confirmCancel,
            List<String> cancelledOrders) {
        var granted = grantedTools(role);
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .system("You help with orders. Ids look like A-1234.");
        granted.forEach(name -> params.addTool(tool(name)));

        var messages = new ArrayList<MessageParam>();
        messages.add(MessageParam.ofUser(prompt));
        // a hard cap, so that a confused or manipulated model cannot loop forever
        for (var turn = 0; turn < MAX_TURNS; turn++) {
            var response = client.messages().create(params.messages(messages).build());
            if (response.stopReason().filter(StopReason.TOOL_USE::equals).isEmpty()) {
                return response;
            }
            messages.add(response.toParam());
            var results = response.content().stream()
                    .flatMap(block -> block.toolUse().stream())
                    .map(call -> ContentBlockParam.ofToolResult(execute(call, granted, confirmCancel, cancelledOrders)))
                    .toList();
            // every result of the turn goes back in one user message
            messages.add(MessageParam.ofUserOfContentBlockParams(results));
        }
        throw new IllegalStateException("No final answer after " + MAX_TURNS + " turns");
    }

    static List<String> grantedTools(Role role) {
        return switch (role) {
            case VIEWER -> List.of(LOOKUP);
            case SUPPORT -> List.of(LOOKUP, CANCEL);
        };
    }

    // the checks live in code: a prompt asks, only the executor enforces
    static ToolResultBlockParam execute(
            ToolUseBlock call, List<String> granted, Predicate<String> confirmCancel, List<String> cancelledOrders) {
        if (!granted.contains(call.name())) {
            return error(call, "Tool is not available to this user.");
        }
        var input = call._input().convert(Map.class);
        if (input == null
                || !(input.get("order_id") instanceof String orderId)
                || !ORDER_ID.matcher(orderId).matches()) {
            return error(call, "Invalid order id.");
        }
        if (LOOKUP.equals(call.name())) {
            return result(call, cancelledOrders.contains(orderId) ? "cancelled" : "open");
        }
        // destructive: the person sees the real argument and decides
        if (!confirmCancel.test(orderId)) {
            return error(call, "The user declined the cancellation.");
        }
        cancelledOrders.add(orderId);
        return result(call, "cancelled");
    }

    private static Tool tool(String name) {
        var description = LOOKUP.equals(name)
                ? "Returns the status of an order. Read only."
                : "Cancels an order. This cannot be undone.";
        return Tool.builder()
                .name(name)
                .description(description)
                .strict(true)
                .inputSchema(Tool.InputSchema.builder()
                        .properties(Tool.InputSchema.Properties.builder()
                                .putAdditionalProperty("order_id", JsonValue.from(Map.of("type", "string")))
                                .build())
                        .required(List.of("order_id"))
                        .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                        .build())
                .build();
    }

    private static ToolResultBlockParam result(ToolUseBlock call, String content) {
        return ToolResultBlockParam.builder()
                .toolUseId(call.id())
                .content(content)
                .build();
    }

    private static ToolResultBlockParam error(ToolUseBlock call, String content) {
        return ToolResultBlockParam.builder()
                .toolUseId(call.id())
                .content(content)
                .isError(true)
                .build();
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        Predicate<String> askPerson =
                orderId -> "yes".equalsIgnoreCase(IO.readln("Cancel order " + orderId + "? (yes/no) "));
        var answer = run(client, Role.SUPPORT, "Please cancel order A-1001.", askPerson, new ArrayList<>());
        System.out.println(AnthropicSampleUtils.text(answer));
        client.close();
    }
}
