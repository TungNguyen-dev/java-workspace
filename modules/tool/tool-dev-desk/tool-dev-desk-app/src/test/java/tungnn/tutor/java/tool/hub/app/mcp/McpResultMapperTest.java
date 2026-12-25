package tungnn.tutor.java.tool.hub.app.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.core.view.ResultView;
import tungnn.tutor.java.tool.hub.core.view.ResultView.Kind;

class McpResultMapperTest {
    private static ResultView view(Kind kind, String text, List<String> cols, List<List<String>> rows, String token) {
        return new ResultView(kind, text, cols, rows, token, "out.docx", 2048, null, 10);
    }

    @Test
    void rendersTextAndMessage() {
        var v = new ResultView(Kind.TEXT, "hello", List.of(), List.of(), null, null, 0, "took a while", 10);

        assertEquals("hello\n\ntook a while", McpResultMapper.render(v));
    }

    @Test
    void rendersATableAsMarkdown() {
        var v = view(Kind.TABLE, null, List.of("a", "b"), List.of(List.of("1", "x|y")), null);

        assertEquals("| a | b |\n| --- | --- |\n| 1 | x\\|y |", McpResultMapper.render(v));
    }

    @Test
    void rendersAFileWithItsPath() {
        var text = McpResultMapper.render(view(Kind.FILE, null, List.of(), List.of(), "/data/mcp-output/x/out.docx"));

        assertTrue(text.startsWith("File written: /data/mcp-output/x/out.docx"));
        assertTrue(text.contains("2.0 KB"));
    }

    @Test
    void flagsPartialAndEmptyResults() {
        assertTrue(McpResultMapper.render(
                        view(Kind.TEXT, "p", List.of(), List.of(), null).asPartial())
                .contains("partial"));
        assertTrue(McpResultMapper.render(view(Kind.EMPTY, "", List.of(), List.of(), null))
                .startsWith("Done"));
    }

    @Test
    void textResultCarriesTheErrorFlag() {
        assertTrue(McpResultMapper.text("boom", true).isError());
        assertFalse(McpResultMapper.text("ok", false).isError());
    }
}
