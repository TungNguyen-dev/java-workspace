package tungnn.tutor.java.ai.chat.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.tool.definition.ToolDefinition;
import tungnn.tutor.java.claude.cli.ClaudeCliResult;

public final class ClaudeCliPromptUtils {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ClaudeCliPromptUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String transcript(List<Message> messages) {
        var turns = messages.stream()
                .filter(m ->
                        m instanceof UserMessage || m instanceof AssistantMessage || m instanceof ToolResponseMessage)
                .toList();
        if (turns.isEmpty()) {
            return "";
        }
        if (turns.size() == 1 && turns.getFirst() instanceof UserMessage only) {
            return only.getText();
        }
        var out = new StringBuilder("<conversation_history>\n");
        for (int i = 0; i < turns.size() - 1; i++) {
            append(out, turns.get(i));
        }
        out.append("</conversation_history>\n\n");
        var last = turns.getLast();
        if (last instanceof UserMessage user) {
            out.append("<current_message>\n").append(user.getText()).append("\n</current_message>");
        } else {
            append(out, last);
        }
        return out.toString();
    }

    private static void append(StringBuilder out, Message message) {
        switch (message) {
            case UserMessage m -> out.append("<user>\n").append(m.getText()).append("\n</user>\n");
            case AssistantMessage m -> {
                if (m.getText() != null && !m.getText().isBlank()) {
                    out.append("<assistant>\n").append(m.getText()).append("\n</assistant>\n");
                }
                for (var call : m.getToolCalls()) {
                    out.append("<tool_call id=\"%s\" name=\"%s\">%s</tool_call>\n"
                            .formatted(call.id(), call.name(), call.arguments()));
                }
            }
            case ToolResponseMessage m -> {
                for (var response : m.getResponses()) {
                    out.append("<tool_result id=\"%s\" name=\"%s\">%s</tool_result>\n"
                            .formatted(response.id(), response.name(), response.responseData()));
                }
            }
            default -> {}
        }
    }

    public static String toolInstructions(List<ToolDefinition> tools) {
        var out = new StringBuilder("You can call these tools. To call tools, return them in `tool_calls`; ")
                .append("the results are sent back in the next message as <tool_result> blocks. ")
                .append("When no tool is needed, leave `tool_calls` empty and put the reply in `answer`.\n\nTools:\n");
        for (var tool : tools) {
            out.append("- ")
                    .append(tool.name())
                    .append(": ")
                    .append(tool.description())
                    .append("\n  input schema: ")
                    .append(tool.inputSchema())
                    .append('\n');
        }
        return out.toString();
    }

    public static String toolSchema(List<ToolDefinition> tools) {
        var schema = MAPPER.createObjectNode().put("type", "object");
        var properties = schema.putObject("properties");
        properties.putObject("answer").put("type", "string");
        var call = properties.putObject("tool_calls").put("type", "array").putObject("items");
        call.put("type", "object");
        var callProperties = call.putObject("properties");
        var names = callProperties.putObject("name").put("type", "string").putArray("enum");
        tools.forEach(tool -> names.add(tool.name()));
        callProperties.putObject("arguments").put("type", "object");
        call.putArray("required").add("name").add("arguments");
        schema.putArray("required").add("answer");
        return schema.toString();
    }

    public static AssistantMessage toAssistantMessage(ClaudeCliResult result, boolean withTools) {
        if (!withTools || result.structuredOutput() == null) {
            return new AssistantMessage(result.text());
        }
        JsonNode node;
        try {
            node = MAPPER.readTree(result.structuredOutput());
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return new AssistantMessage(result.text());
        }
        var calls = new ArrayList<AssistantMessage.ToolCall>();
        var requested = node.path("tool_calls");
        for (int i = 0; i < requested.size(); i++) {
            var call = requested.get(i);
            var arguments = call.has("arguments") ? call.get("arguments") : MAPPER.createObjectNode();
            calls.add(new AssistantMessage.ToolCall(
                    "call_" + UUID.randomUUID(), "function", call.path("name").asText(), arguments.toString()));
        }
        return AssistantMessage.builder()
                .content(node.path("answer").asText(""))
                .toolCalls(calls)
                .build();
    }
}
