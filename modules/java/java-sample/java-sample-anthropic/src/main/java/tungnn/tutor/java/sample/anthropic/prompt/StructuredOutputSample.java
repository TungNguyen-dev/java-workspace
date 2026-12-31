package tungnn.tutor.java.sample.anthropic.prompt;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class StructuredOutputSample {

    public enum Status {
        OK,
        TRUNCATED,
        REFUSED,
        SCHEMA_FAILED,
        INVALID,
        INCOMPLETE
    }

    public record Ticket(String category, String urgency, String summary) {}

    public record Extraction(Status status, Ticket ticket) {}

    private static final List<String> CATEGORIES = List.of("billing", "bug", "other");
    private static final List<String> URGENCIES = List.of("low", "high");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private StructuredOutputSample() {}

    public static Extraction extract(AnthropicClient client, String email) {
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .outputConfig(OutputConfig.builder()
                        .effort(OutputConfig.Effort.LOW)
                        .format(JsonOutputFormat.builder().schema(schema()).build())
                        .build())
                .addUserMessage("Classify this support email.\n<email>\n" + email + "\n</email>")
                .build();
        var result = parse(client.messages().create(params));
        // a mismatch is rare and the request itself is valid, so one more attempt is worth it
        return result.status() == Status.SCHEMA_FAILED ? parse(client.messages().create(params)) : result;
    }

    static Extraction parse(Message message) {
        // only end_turn guarantees JSON that matches the schema
        var stopReason = message.stopReason().orElse(null);
        if (StopReason.MAX_TOKENS.equals(stopReason)) {
            return failed(Status.TRUNCATED);
        }
        if (StopReason.REFUSAL.equals(stopReason)) {
            return failed(Status.REFUSED);
        }
        if (StopReason.SCHEMA_ENFORCEMENT_FAILED.equals(stopReason)) {
            return failed(Status.SCHEMA_FAILED);
        }
        if (!StopReason.END_TURN.equals(stopReason)) {
            return failed(Status.INCOMPLETE);
        }
        try {
            var json = MAPPER.readTree(AnthropicSampleUtils.text(message));
            var ticket = new Ticket(
                    json.path("category").asText(),
                    json.path("urgency").asText(),
                    json.path("summary").asText());
            // the schema cannot enforce everything (string length, for one), so check again in code
            var valid = CATEGORIES.contains(ticket.category())
                    && URGENCIES.contains(ticket.urgency())
                    && !ticket.summary().isBlank();
            return valid ? new Extraction(Status.OK, ticket) : failed(Status.INVALID);
        } catch (JsonProcessingException e) {
            return failed(Status.INVALID);
        }
    }

    private static Extraction failed(Status status) {
        return new Extraction(status, null);
    }

    private static JsonOutputFormat.Schema schema() {
        return JsonOutputFormat.Schema.builder()
                .putAdditionalProperty("type", JsonValue.from("object"))
                .putAdditionalProperty(
                        "properties",
                        JsonValue.from(Map.of(
                                "category", Map.of("type", "string", "enum", CATEGORIES),
                                "urgency", Map.of("type", "string", "enum", URGENCIES),
                                "summary", Map.of("type", "string"))))
                .putAdditionalProperty("required", JsonValue.from(List.of("category", "urgency", "summary")))
                .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                .build();
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        System.out.println(extract(client, "I was charged twice this month, please refund one payment today."));
        client.close();
    }
}
