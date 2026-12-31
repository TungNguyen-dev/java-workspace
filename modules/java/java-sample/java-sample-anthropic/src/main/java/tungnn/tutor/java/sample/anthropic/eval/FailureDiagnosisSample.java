package tungnn.tutor.java.sample.anthropic.eval;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.Tool;
import com.anthropic.models.messages.ToolResultBlockParam;
import com.anthropic.models.messages.ToolUseBlock;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class FailureDiagnosisSample {

    private static final List<String> PRIORITIES = List.of("low", "medium", "high");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public enum Failure {
        NONE,
        TRUNCATED,
        REFUSED,
        OTHER_STOP_REASON,
        SCHEMA_MISMATCH,
        TOOL_ERROR,
        API_ERROR,
        CONNECTION_ERROR
    }

    public record Diagnosis(Failure failure, String requestId, String detail) {}

    private record Reply(Message message, String requestId) {}

    private FailureDiagnosisSample() {}

    public static Diagnosis triage(AnthropicClient client, String ticket, long maxTokens) {
        var params = base(maxTokens)
                .outputConfig(OutputConfig.builder()
                        .effort(OutputConfig.Effort.LOW)
                        .format(priorityFormat())
                        .build())
                .addUserMessage("Set the priority of this support ticket: " + ticket)
                .build();
        return diagnose(() -> {
            var reply = send(client, params);
            return checkStopReason(reply, StopReason.END_TURN, () -> checkPriority(reply));
        });
    }

    public static Diagnosis askWithTool(
            AnthropicClient client, String question, Function<String, String> orderStatus, long maxTokens) {
        var params = base(maxTokens)
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .addTool(orderTool())
                .addUserMessage(question);
        return diagnose(() -> {
            var first = send(client, params.build());
            if (!isStopReason(first, StopReason.TOOL_USE)) {
                return checkStopReason(first, StopReason.END_TURN, () -> success(first));
            }
            var errors = new ArrayList<String>();
            // every tool_use needs a tool_result, all in one user message, failed calls included
            var results = first.message().content().stream()
                    .flatMap(block -> block.toolUse().stream())
                    .map(call -> ContentBlockParam.ofToolResult(run(call, orderStatus, errors)))
                    .toList();
            var second = send(
                    client,
                    params.addMessage(first.message())
                            .addUserMessageOfContentBlockParams(results)
                            .build());
            return checkStopReason(second, StopReason.END_TURN, () -> {
                if (errors.isEmpty()) {
                    return success(second);
                }
                return new Diagnosis(
                        Failure.TOOL_ERROR,
                        first.requestId(),
                        String.join("; ", errors) + " | answer: " + AnthropicSampleUtils.text(second.message()));
            });
        });
    }

    private static MessageCreateParams.Builder base(long maxTokens) {
        return MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(maxTokens);
    }

    private static Reply send(AnthropicClient client, MessageCreateParams params) {
        // the request id is a response header, so it is only reachable through the raw response
        try (var response = client.messages().withRawResponse().create(params)) {
            return new Reply(response.parse(), response.requestId().orElse("unknown"));
        }
    }

    private interface Call {
        Diagnosis run();
    }

    private static Diagnosis diagnose(Call call) {
        try {
            return call.run();
        } catch (AnthropicServiceException e) {
            return new Diagnosis(
                    Failure.API_ERROR,
                    e.requestId().orElse("unknown"),
                    e.statusCode() + " " + e.errorType().map(Object::toString).orElse("unknown"));
        } catch (AnthropicIoException e) {
            return new Diagnosis(Failure.CONNECTION_ERROR, "none", e.getMessage());
        }
    }

    private static boolean isStopReason(Reply reply, StopReason expected) {
        return reply.message().stopReason().filter(expected::equals).isPresent();
    }

    private static Diagnosis checkStopReason(Reply reply, StopReason expected, Call next) {
        if (isStopReason(reply, expected)) {
            return next.run();
        }
        var message = reply.message();
        var stopReason = message.stopReason().map(StopReason::toString).orElse("none");
        var usage = ", output tokens: " + message.usage().outputTokens();
        return switch (stopReason) {
            case "max_tokens" -> new Diagnosis(Failure.TRUNCATED, reply.requestId(), stopReason + usage);
            case "refusal" ->
                new Diagnosis(
                        Failure.REFUSED,
                        reply.requestId(),
                        "category: "
                                + message.stopDetails()
                                        .flatMap(details -> details.category())
                                        .map(Object::toString)
                                        .orElse("unspecified"));
            case "schema_enforcement_failed" -> new Diagnosis(Failure.SCHEMA_MISMATCH, reply.requestId(), stopReason);
            default -> new Diagnosis(Failure.OTHER_STOP_REASON, reply.requestId(), stopReason + usage);
        };
    }

    private static Diagnosis success(Reply reply) {
        return new Diagnosis(Failure.NONE, reply.requestId(), AnthropicSampleUtils.text(reply.message()));
    }

    private static Diagnosis checkPriority(Reply reply) {
        // a schema does not replace validation: enum values can come back with different capitalization
        try {
            var priority = MAPPER.readTree(AnthropicSampleUtils.text(reply.message()))
                    .path("priority")
                    .asText()
                    .toLowerCase(Locale.ROOT);
            if (PRIORITIES.contains(priority)) {
                return new Diagnosis(Failure.NONE, reply.requestId(), priority);
            }
            return new Diagnosis(Failure.SCHEMA_MISMATCH, reply.requestId(), "unexpected priority '" + priority + "'");
        } catch (JsonProcessingException e) {
            return new Diagnosis(Failure.SCHEMA_MISMATCH, reply.requestId(), "answer is not JSON");
        }
    }

    private static ToolResultBlockParam run(
            ToolUseBlock call, Function<String, String> orderStatus, List<String> errors) {
        var result = ToolResultBlockParam.builder().toolUseId(call.id());
        try {
            JsonNode orderId = MAPPER.valueToTree(call._input()).path("order_id");
            if (!orderId.isTextual()) {
                throw new IllegalArgumentException("order_id must be a string");
            }
            return result.content(orderStatus.apply(orderId.asText())).build();
        } catch (IllegalArgumentException e) {
            // tell the model what was wrong, so it can correct the input or explain the failure
            errors.add(e.getMessage());
            return result.content(e.getMessage()).isError(true).build();
        }
    }

    private static Tool orderTool() {
        return Tool.builder()
                .name("get_order_status")
                .description("Look up the shipping status of an order. Order ids look like ORD-1234.")
                .inputSchema(Tool.InputSchema.builder()
                        .properties(JsonValue.from(Map.of("order_id", Map.of("type", "string"))))
                        .addRequired("order_id")
                        .build())
                .build();
    }

    private static JsonOutputFormat priorityFormat() {
        var schema = JsonOutputFormat.Schema.builder()
                .putAdditionalProperty("type", JsonValue.from("object"))
                .putAdditionalProperty(
                        "properties", JsonValue.from(Map.of("priority", Map.of("type", "string", "enum", PRIORITIES))))
                .putAdditionalProperty("required", JsonValue.from(List.of("priority")))
                .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                .build();
        return JsonOutputFormat.builder().schema(schema).build();
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var ticket = "Checkout fails for every customer since this morning.";
        System.out.println(triage(client, ticket, 1024));
        // deliberately too small, to show the max_tokens stop reason
        System.out.println(triage(client, ticket, 16));
        Function<String, String> lookup = orderId -> {
            if (!"ORD-1001".equals(orderId)) {
                throw new IllegalArgumentException("No order " + orderId);
            }
            return "shipped";
        };
        System.out.println(askWithTool(client, "Where is order ORD-9999?", lookup, 1024));
        client.close();
    }
}
