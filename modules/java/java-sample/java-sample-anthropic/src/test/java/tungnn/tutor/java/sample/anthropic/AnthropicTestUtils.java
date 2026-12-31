package tungnn.tutor.java.sample.anthropic;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.UncheckedIOException;
import tungnn.tutor.java.testing.StubServer;

public final class AnthropicTestUtils {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AnthropicTestUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static AnthropicClient client(String baseUrl) {
        return AnthropicOkHttpClient.builder()
                .apiKey("test-key")
                .baseUrl(baseUrl)
                .maxRetries(0)
                .build();
    }

    public static JsonNode body(StubServer.Request request) {
        try {
            return MAPPER.readTree(request.body());
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }
}
