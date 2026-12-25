package tungnn.tutor.java.tool.hub.app.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.core.view.FieldViewFactory;

class McpInputBinderTest {
    @TempDir
    private Path dir;

    private static List<tungnn.tutor.java.tool.hub.core.view.FieldView> fields(ParamSpec... specs) {
        return FieldViewFactory.of(List.of(specs));
    }

    @Test
    void convertsScalarsLikeTheWebForm() {
        var bound = McpInputBinder.bind(
                fields(
                        new ParamSpec("n", "number", true, "N"),
                        new ParamSpec("flag", "boolean", false, "Flag"),
                        new ParamSpec("mode", "enum:a|b", false, "Mode", "a"),
                        new ParamSpec("s", "string", false, "S")),
                Map.of("n", 3, "flag", true, "s", "hi"));

        assertTrue(bound.errors().isEmpty());
        assertEquals(new BigDecimal("3"), bound.input().get("n"));
        assertEquals(true, bound.input().get("flag"));
        assertEquals("a", bound.input().get("mode"));
        assertEquals("hi", bound.input().get("s"));
        assertEquals("true", bound.values().get("flag"));
    }

    @Test
    void reportsMissingRequiredBadNumberAndBadEnum() {
        var bound = McpInputBinder.bind(
                fields(
                        new ParamSpec("req", "string", true, "Req"),
                        new ParamSpec("n", "number", false, "N"),
                        new ParamSpec("mode", "enum:a|b", false, "Mode")),
                Map.of("n", "nan", "mode", "c"));

        assertEquals(3, bound.errors().size());
    }

    @Test
    void skipsFieldsWhoseConditionIsNotMet() {
        var bound = McpInputBinder.bind(
                fields(
                        new ParamSpec("source", "enum:a|b", true, "Source", "a"),
                        new ParamSpec("first", "string", true, "First").withVisibleWhen("source=a"),
                        new ParamSpec("second", "number", true, "Second").withVisibleWhen("source=b")),
                Map.of("first", "x", "second", "nan"));

        assertTrue(bound.errors().isEmpty());
        assertEquals(Map.of("source", "a", "first", "x"), bound.input());
    }

    @Test
    void readsFilesAndFolders() throws Exception {
        Path one = Files.writeString(dir.resolve("one.txt"), "1");
        Path tree = Files.createDirectories(dir.resolve("tree/sub"));
        Files.writeString(tree.resolve("a.txt"), "a");
        Files.writeString(tree.getParent().resolve("b.txt"), "b");
        var fields = fields(
                new ParamSpec("one", "file", true, "One"),
                new ParamSpec("many", "files", false, "Many"),
                new ParamSpec("dir", "folder", false, "Dir"));

        var bound = McpInputBinder.bind(
                fields,
                Map.of(
                        "one",
                        one.toString(),
                        "many",
                        List.of(one.toString()),
                        "dir",
                        tree.getParent().toString()));

        assertTrue(bound.errors().isEmpty(), bound.errors().toString());
        assertEquals("one.txt", ((ToolFile) bound.input().get("one")).filename());
        assertEquals(1, ((List<?>) bound.input().get("many")).size());
        @SuppressWarnings("unchecked")
        var folder = (List<ToolFile>) bound.input().get("dir");
        assertEquals(
                List.of("b.txt", "sub/a.txt"),
                folder.stream().map(ToolFile::filename).toList());
    }

    @Test
    void rejectsMissingAndOversizedFiles() throws Exception {
        Path big = dir.resolve("big.bin");
        try (var out = Files.newByteChannel(
                big, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE)) {
            out.position(McpInputBinder.MAX_FILE_BYTES);
            out.write(java.nio.ByteBuffer.wrap(new byte[] {1}));
        }
        var fields = fields(new ParamSpec("one", "file", true, "One"));

        assertFalse(McpInputBinder.bind(
                        fields, Map.of("one", dir.resolve("nope.txt").toString()))
                .errors()
                .isEmpty());
        assertFalse(McpInputBinder.bind(fields, Map.of("one", big.toString()))
                .errors()
                .isEmpty());
        assertFalse(McpInputBinder.bind(fields, Map.of()).errors().isEmpty());
    }

    @Test
    void rejectsAnOptionTheControllerDoesNotAllow() {
        var specs = fields(
                new ParamSpec("provider", "enum:a|b", true, "Provider"),
                new ParamSpec("model", "enum:m1|m2", true, "Model")
                        .withOptionsBy("provider", Map.of("a", List.of("m1"), "b", List.of("m2"))));

        var bound = McpInputBinder.bind(specs, Map.of("provider", "a", "model", "m2"));

        assertEquals(1, bound.errors().size());
        assertTrue(bound.errors().getFirst().contains("not available for provider 'a'"));
        assertTrue(McpInputBinder.bind(specs, Map.of("provider", "a", "model", "m1"))
                .errors()
                .isEmpty());
    }
}
