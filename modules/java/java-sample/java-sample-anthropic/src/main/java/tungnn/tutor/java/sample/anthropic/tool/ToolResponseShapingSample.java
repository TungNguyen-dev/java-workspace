package tungnn.tutor.java.sample.anthropic.tool;

import com.anthropic.models.messages.Tool;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;
import tungnn.tutor.java.sample.anthropic.agent.AgentLoopSample;

public final class ToolResponseShapingSample {

    public static final String NAME = "search_orders";

    public static final String DESCRIPTION =
            "Search orders by status. Returns at most 3 orders per call, with the offset of the next page if any.";

    static final int PAGE_SIZE = 3;

    private static final List<String> STATUSES = List.of("open", "shipped", "cancelled");

    public static final Map<String, Object> PROPERTIES = Map.of(
            "status", Map.of("type", "string", "enum", STATUSES),
            "offset", Map.of("type", "integer", "description", "Number of matches to skip, 0 for the first page"),
            "detail", Map.of("type", "string", "enum", List.of("concise", "detailed")));

    public static final List<String> REQUIRED = List.of("status");

    private record Order(String id, String status, String customer, long totalCents, String internalTraceId) {}

    private static final List<Order> ORDERS = List.of(
            new Order("A-1001", "open", "Lan", 1250, "trace-9f1c"),
            new Order("A-1002", "shipped", "Minh", 990, "trace-07aa"),
            new Order("A-1003", "open", "Hoa", 4300, "trace-51be"),
            new Order("A-1004", "open", "Nam", 780, "trace-c2d4"),
            new Order("A-1005", "open", "Vy", 15000, "trace-88e0"));

    private ToolResponseShapingSample() {}

    public static Tool tool() {
        return ToolUseSample.strictTool(NAME, DESCRIPTION, PROPERTIES, REQUIRED);
    }

    public static Map<String, Function<Map<?, ?>, String>> handlers() {
        return Map.of(NAME, ToolResponseShapingSample::search);
    }

    public static String search(Map<?, ?> input) {
        var status = input.get("status");
        if (!(status instanceof String wanted) || !STATUSES.contains(wanted)) {
            // an actionable error tells the model how to fix the call
            throw new IllegalArgumentException("status must be one of " + STATUSES);
        }
        var offset = input.get("offset") instanceof Number number ? number.intValue() : 0;
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be 0 or more");
        }
        var detailed = "detailed".equals(input.get("detail"));

        var matches =
                ORDERS.stream().filter(order -> order.status().equals(wanted)).toList();
        if (offset >= matches.size()) {
            return "No " + wanted + " orders at offset " + offset + "; total " + matches.size() + ".";
        }
        var end = Math.min(offset + PAGE_SIZE, matches.size());
        // only the fields the model can act on: no internal ids, and details on request
        var page = matches.subList(offset, end).stream()
                .map(order -> detailed
                        ? "%s | %s | %d.%02d USD"
                                .formatted(
                                        order.id(),
                                        order.customer(),
                                        order.totalCents() / 100,
                                        order.totalCents() % 100)
                        : order.id())
                .collect(Collectors.joining("\n"));
        var footer = "Showing " + (offset + 1) + "-" + end + " of " + matches.size() + " " + wanted + " orders.";
        if (end < matches.size()) {
            footer += " Call again with offset=" + end + " for more.";
        }
        return page + "\n" + footer;
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var result =
                AgentLoopSample.run(client, "Who has open orders, and for how much?", List.of(tool()), handlers(), 5);
        System.out.println(result.outcome() + ": " + result.text());
        client.close();
    }
}
