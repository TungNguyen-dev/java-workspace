package tungnn.tutor.java.sample.anthropic.messages;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.InternalServerException;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import java.time.Duration;
import tungnn.tutor.java.sample.anthropic.AnthropicSampleUtils;

public final class ErrorHandlingSample {

    public enum Status {
        COMPLETED,
        TRUNCATED,
        CONTEXT_WINDOW_EXCEEDED,
        REFUSED,
        RATE_LIMITED,
        OVERLOADED,
        SERVER_ERROR,
        API_ERROR,
        CONNECTION_ERROR
    }

    public record Result(Status status, String detail) {}

    private ErrorHandlingSample() {}

    public static AnthropicClient tuned(AnthropicClient client, int maxRetries, Duration timeout) {
        // the SDK already retries connection errors, 408, 409, 429 and 5xx with backoff and honours retry-after,
        // so tune it instead of writing a retry loop
        return client.withOptions(options -> options.maxRetries(maxRetries).timeout(timeout));
    }

    public static Result ask(AnthropicClient client, String prompt, long maxTokens) {
        var params = MessageCreateParams.builder()
                .model(AnthropicSampleUtils.DEFAULT_MODEL)
                .maxTokens(maxTokens)
                .outputConfig(
                        OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .addUserMessage(prompt)
                .build();
        try {
            return inspect(client.messages().create(params));
        } catch (RateLimitException e) {
            var retryAfter = e.headers().values("retry-after");
            return new Result(Status.RATE_LIMITED, "retry-after: " + String.join(",", retryAfter));
        } catch (OverloadedException e) {
            // OverloadedException extends InternalServerException, so it has to be caught first
            return new Result(Status.OVERLOADED, e.getMessage());
        } catch (InternalServerException e) {
            return new Result(Status.SERVER_ERROR, e.getMessage());
        } catch (AnthropicServiceException e) {
            return new Result(Status.API_ERROR, e.statusCode() + ": " + e.getMessage());
        } catch (AnthropicIoException e) {
            return new Result(Status.CONNECTION_ERROR, e.getMessage());
        }
    }

    private static Result inspect(Message message) {
        // a successful HTTP call can still carry an incomplete or empty answer
        var stopReason = message.stopReason().orElse(StopReason.END_TURN);
        var text = AnthropicSampleUtils.text(message);
        if (stopReason.equals(StopReason.MAX_TOKENS)) {
            return new Result(Status.TRUNCATED, text);
        }
        if (stopReason.equals(StopReason.MODEL_CONTEXT_WINDOW_EXCEEDED)) {
            return new Result(Status.CONTEXT_WINDOW_EXCEEDED, text);
        }
        if (stopReason.equals(StopReason.REFUSAL)) {
            var category = message.stopDetails()
                    .flatMap(details -> details.category())
                    .map(Object::toString)
                    .orElse("unspecified");
            return new Result(Status.REFUSED, "category: " + category);
        }
        return new Result(Status.COMPLETED, text);
    }

    static void main() {
        var client = tuned(AnthropicSampleUtils.clientFromEnv(), 4, Duration.ofSeconds(60));
        System.out.println(ask(client, "Name three HTTP status codes.", 1024));
        // deliberately too small, to show the max_tokens stop reason
        System.out.println(ask(client, "Explain garbage collection in detail.", 64));
        client.close();
    }
}
