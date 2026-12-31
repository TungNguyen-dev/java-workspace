package tungnn.tutor.java.sample.anthropic.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import tungnn.tutor.java.sample.anthropic.tool.ToolResponseShapingSample;

public final class McpStdioServerSample {

    // last revision with the initialize handshake; see notes/08-tools-mcp.md
    static final String PROTOCOL_VERSION = "2025-11-25";

    private static final int PARSE_ERROR = -32700;
    private static final int INVALID_REQUEST = -32600;
    private static final int METHOD_NOT_FOUND = -32601;
    private static final int INVALID_PARAMS = -32602;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private McpStdioServerSample() {}

    public static void serve(InputStream in, OutputStream out) throws IOException {
        var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        for (var line = reader.readLine(); line != null; line = reader.readLine()) {
            if (line.isBlank()) {
                continue;
            }
            var response = handle(line);
            if (response != null) {
                // one message per line; stdout must carry nothing else, so log to stderr
                out.write((MAPPER.writeValueAsString(response) + "\n").getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        }
    }

    private static ObjectNode handle(String line) {
        JsonNode request;
        try {
            request = MAPPER.readTree(line);
        } catch (JsonProcessingException e) {
            return error(null, PARSE_ERROR, "Parse error");
        }
        if (!request.isObject() || !request.path("method").isTextual()) {
            return error(request.get("id"), INVALID_REQUEST, "Invalid request");
        }
        var id = request.get("id");
        // a message without an id is a notification and never gets a response
        if (id == null) {
            return null;
        }
        var params = request.path("params");
        return switch (request.path("method").asText()) {
            case "initialize" -> result(id, initialize());
            case "ping" -> result(id, MAPPER.createObjectNode());
            case "tools/list" -> result(id, listTools());
            case "tools/call" -> callTool(id, params);
            default -> error(id, METHOD_NOT_FOUND, "Method not found");
        };
    }

    private static ObjectNode initialize() {
        var result = MAPPER.createObjectNode().put("protocolVersion", PROTOCOL_VERSION);
        result.putObject("capabilities").putObject("tools");
        result.putObject("serverInfo").put("name", "orders-sample").put("version", "1.0.0");
        return result;
    }

    private static ObjectNode listTools() {
        var result = MAPPER.createObjectNode();
        var tool = result.putArray("tools")
                .addObject()
                .put("name", ToolResponseShapingSample.NAME)
                .put("description", ToolResponseShapingSample.DESCRIPTION);
        tool.set(
                "inputSchema",
                MAPPER.valueToTree(Map.of(
                        "type",
                        "object",
                        "properties",
                        ToolResponseShapingSample.PROPERTIES,
                        "required",
                        ToolResponseShapingSample.REQUIRED,
                        "additionalProperties",
                        false)));
        return result;
    }

    private static ObjectNode callTool(JsonNode id, JsonNode params) {
        if (!ToolResponseShapingSample.NAME.equals(params.path("name").asText())) {
            return error(
                    id, INVALID_PARAMS, "Unknown tool: " + params.path("name").asText());
        }
        var arguments = params.path("arguments");
        String text;
        var failed = false;
        try {
            text = ToolResponseShapingSample.search(
                    arguments.isObject() ? MAPPER.convertValue(arguments, Map.class) : Map.of());
        } catch (IllegalArgumentException e) {
            // a failed tool is a successful JSON-RPC response with isError, so the model can read it
            text = e.getMessage();
            failed = true;
        }
        var result = MAPPER.createObjectNode().put("isError", failed);
        result.putArray("content").addObject().put("type", "text").put("text", text);
        return result(id, result);
    }

    private static ObjectNode result(JsonNode id, ObjectNode result) {
        var response = MAPPER.createObjectNode().put("jsonrpc", "2.0");
        response.set("id", id);
        response.set("result", result);
        return response;
    }

    private static ObjectNode error(JsonNode id, int code, String message) {
        var response = MAPPER.createObjectNode().put("jsonrpc", "2.0");
        response.set("id", id);
        response.putObject("error").put("code", code).put("message", message);
        return response;
    }

    static void main() throws IOException {
        serve(System.in, System.out);
    }
}
