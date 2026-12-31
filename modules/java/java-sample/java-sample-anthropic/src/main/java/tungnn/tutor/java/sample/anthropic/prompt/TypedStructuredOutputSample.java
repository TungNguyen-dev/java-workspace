package tungnn.tutor.java.sample.anthropic.prompt;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.helpers.MessageAccumulator;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.StructuredOutputConfig;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class TypedStructuredOutputSample {

    public enum Category {
        BILLING,
        BUG,
        OTHER
    }

    public enum Urgency {
        LOW,
        HIGH
    }

    public record Ticket(Category category, Urgency urgency, String summary) {}

    public record Extraction(StructuredOutputSample.Status status, Ticket ticket) {}

    private TypedStructuredOutputSample() {}

    public static Extraction extract(AnthropicClient client, String email) {
        var params = params(email);
        var result = parse(client.messages().create(params));
        // a mismatch is rare and the request itself is valid, so one more attempt is worth it
        return result.status() == StructuredOutputSample.Status.SCHEMA_FAILED
                ? parse(client.messages().create(params))
                : result;
    }

    public static Extraction extractStreaming(AnthropicClient client, String email, Consumer<String> onText) {
        var accumulator = MessageAccumulator.create();
        var stopped = new AtomicBoolean();
        try (var response = client.messages().createStreaming(params(email))) {
            response.stream()
                    .peek(accumulator::accumulate)
                    .peek(event -> {
                        if (event.isMessageStop()) {
                            stopped.set(true);
                        }
                    })
                    .flatMap(event -> event.contentBlockDelta().stream())
                    .flatMap(event -> event.delta().text().stream())
                    .forEach(delta -> onText.accept(delta.text()));
        }
        // the accumulator refuses to build a message from a stream that was cut off
        if (!stopped.get()) {
            return failed(StructuredOutputSample.Status.INCOMPLETE);
        }
        // no retry here: the deltas already delivered to onText cannot be taken back
        return parse(accumulator.message(Ticket.class));
    }

    static Extraction parse(StructuredMessage<Ticket> message) {
        // only end_turn guarantees JSON that matches the schema
        var stopReason = message.stopReason().orElse(null);
        if (StopReason.MAX_TOKENS.equals(stopReason)) {
            return failed(StructuredOutputSample.Status.TRUNCATED);
        }
        if (StopReason.REFUSAL.equals(stopReason)) {
            return failed(StructuredOutputSample.Status.REFUSED);
        }
        if (StopReason.SCHEMA_ENFORCEMENT_FAILED.equals(stopReason)) {
            return failed(StructuredOutputSample.Status.SCHEMA_FAILED);
        }
        if (!StopReason.END_TURN.equals(stopReason)) {
            return failed(StructuredOutputSample.Status.INCOMPLETE);
        }
        try {
            // the schema cannot enforce everything (string length, for one), so check again in code
            return message.content().stream()
                    .flatMap(block -> block.text().stream())
                    .findFirst()
                    .map(block -> block.text())
                    .filter(ticket -> ticket.category() != null
                            && ticket.urgency() != null
                            && ticket.summary() != null
                            && !ticket.summary().isBlank())
                    .map(ticket -> new Extraction(StructuredOutputSample.Status.OK, ticket))
                    .orElseGet(() -> failed(StructuredOutputSample.Status.INVALID));
        } catch (AnthropicInvalidDataException e) {
            return failed(StructuredOutputSample.Status.INVALID);
        }
    }

    private static StructuredMessageCreateParams<Ticket> params(String email) {
        return MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(1024)
                .outputConfig(StructuredOutputConfig.<Ticket>builder()
                        .effort(OutputConfig.Effort.LOW)
                        .format(Ticket.class)
                        .build())
                .addUserMessage("Classify this support email.\n<email>\n" + email + "\n</email>")
                .build();
    }

    private static Extraction failed(StructuredOutputSample.Status status) {
        return new Extraction(status, null);
    }

    static void main() {
        var client = AnthropicSampleUtils.clientFromEnv();
        var email = "I was charged twice this month, please refund one payment today.";
        System.out.println(extract(client, email));
        var streamed = extractStreaming(client, email, System.out::print);
        System.out.println();
        System.out.println(streamed);
        client.close();
    }
}
