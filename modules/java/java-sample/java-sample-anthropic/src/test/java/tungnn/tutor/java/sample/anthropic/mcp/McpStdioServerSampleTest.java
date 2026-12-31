package tungnn.tutor.java.sample.anthropic.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.testing.FixtureUtils;

class McpStdioServerSampleTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void answersEachRequestOnItsOwnLineAndSkipsNotifications() throws IOException {
        var out = new ByteArrayOutputStream();

        McpStdioServerSample.serve(
                new ByteArrayInputStream(FixtureUtils.read("mcp/session.jsonl").getBytes(StandardCharsets.UTF_8)), out);

        List<JsonNode> responses = new ArrayList<>();
        for (var line : out.toString(StandardCharsets.UTF_8).split("\n")) {
            responses.add(mapper.readTree(line));
        }
        assertThat(responses)
                .extracting(response -> response.path("id").asText())
                .containsExactly("1", "2", "3", "4", "5", "six", "null", "null");
        assertThat(responses.get(0).path("result").path("protocolVersion").asText())
                .isEqualTo(McpStdioServerSample.PROTOCOL_VERSION);
        assertThat(responses.get(0).path("result").path("capabilities").has("tools"))
                .isTrue();
        var tool = responses.get(1).path("result").path("tools").path(0);
        assertThat(tool.path("name").asText()).isEqualTo("search_orders");
        assertThat(tool.path("inputSchema").path("required").path(0).asText()).isEqualTo("status");
        var success = responses.get(2).path("result");
        assertThat(success.path("isError").asBoolean()).isFalse();
        assertThat(success.path("content").path(0).path("text").asText()).contains("A-1001");
        var failure = responses.get(3).path("result");
        assertThat(failure.path("isError").asBoolean()).isTrue();
        assertThat(failure.path("content").path(0).path("text").asText()).contains("status must be one of");
        assertThat(responses.subList(4, 8))
                .extracting(response -> response.path("error").path("code").asInt())
                .containsExactly(-32602, -32601, -32700, -32600);
    }

    @Test
    void exampleConfigurationStartsThisServer() throws IOException {
        var config = mapper.readTree(Path.of("examples", "mcp.example.json").toFile());

        var args = config.path("mcpServers").path("orders-sample").path("args");

        assertThat(args.path(args.size() - 1).asText()).isEqualTo(McpStdioServerSample.class.getName());
    }
}
