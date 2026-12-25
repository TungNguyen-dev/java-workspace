package tungnn.tutor.java.tool.hub.app.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.core.view.FieldViewFactory;

class McpSchemaUtilsTest {
    @SuppressWarnings("unchecked")
    private static Map<String, Object> property(Map<String, Object> schema, String name) {
        return (Map<String, Object>) ((Map<String, Object>) schema.get("properties")).get(name);
    }

    @Test
    void mapsEveryParamTypeToAJsonSchemaType() {
        var schema = McpSchemaUtils.inputSchema(FieldViewFactory.of(List.of(
                new ParamSpec("text", "text", true, "Body"),
                new ParamSpec("count", "number", false, "Count"),
                new ParamSpec("flag", "boolean", false, "Flag"),
                new ParamSpec("mode", "enum:fast|slow", false, "Mode", "fast"),
                new ParamSpec("one", "file", false, "One"),
                new ParamSpec("many", "files", false, "Many"),
                new ParamSpec("dir", "folder", false, "Dir"))));

        assertEquals("object", schema.get("type"));
        assertEquals("string", property(schema, "text").get("type"));
        assertEquals("number", property(schema, "count").get("type"));
        assertEquals("boolean", property(schema, "flag").get("type"));
        assertEquals(List.of("fast", "slow"), property(schema, "mode").get("enum"));
        assertEquals("string", property(schema, "one").get("type"));
        assertEquals("array", property(schema, "many").get("type"));
        assertEquals("string", property(schema, "dir").get("type"));
        assertTrue(property(schema, "mode").get("description").toString().contains("Default: fast"));
    }

    @Test
    void describesAFieldWithItsMcpHintInsteadOfTheFormHint() {
        var schema = McpSchemaUtils.inputSchema(FieldViewFactory.of(List.of(
                new ParamSpec("a", "string", false, "A", null, "form text").withMcpHint("mcp text"),
                new ParamSpec("b", "string", false, "B", null, "form text"),
                new ParamSpec("c", "string", false, "C"))));

        assertEquals("A. mcp text", property(schema, "a").get("description"));
        assertEquals("B. form text", property(schema, "b").get("description"));
        assertEquals("C", property(schema, "c").get("description"));
    }

    @Test
    void requiresOnlyUnconditionalRequiredFields() {
        var schema = McpSchemaUtils.inputSchema(FieldViewFactory.of(List.of(
                new ParamSpec("a", "string", true, "A"),
                new ParamSpec("b", "string", true, "B").withVisibleWhen("a=x"),
                new ParamSpec("c", "string", false, "C"),
                new ParamSpec("d", "enum:x|y", true, "D", "x"))));

        assertEquals(List.of("a"), schema.get("required"));
        assertTrue(property(schema, "b").get("description").toString().contains("Only used when a=x"));
    }

    @Test
    void omitsRequiredWhenNothingIsRequired() {
        var schema = McpSchemaUtils.inputSchema(FieldViewFactory.of(List.of(new ParamSpec("a", "string", false, "A"))));

        assertFalse(schema.containsKey("required"));
    }

    @Test
    void sanitizesToolNames() {
        assertEquals("pipeline-demo", McpSchemaUtils.toolName("pipeline-demo"));
        assertEquals("a_b_c", McpSchemaUtils.toolName("a.b:c"));
        assertEquals(64, McpSchemaUtils.toolName("x".repeat(100)).length());
    }
}
