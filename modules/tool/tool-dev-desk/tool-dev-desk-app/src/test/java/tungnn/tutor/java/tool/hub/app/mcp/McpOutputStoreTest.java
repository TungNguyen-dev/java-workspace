package tungnn.tutor.java.tool.hub.app.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.hub.api.ToolFile;

class McpOutputStoreTest {
    @TempDir
    private Path dir;

    @Test
    void writesTheFileUnderItsOwnDirectory() throws Exception {
        var store = new McpOutputStore(dir);

        Path written = Path.of(store.write(new ToolFile("out.txt", "text/plain", "data".getBytes())));

        assertEquals("data", Files.readString(written));
        assertEquals(dir.toAbsolutePath(), written.getParent().getParent());
    }

    @Test
    void keepsAHostileFilenameInsideTheStore() throws Exception {
        var store = new McpOutputStore(dir.resolve("store"));

        Path written = Path.of(store.write(new ToolFile("../../evil.txt", null, new byte[] {1})));

        assertTrue(written.startsWith(dir.resolve("store").toAbsolutePath()));
        assertEquals("evil.txt", written.getFileName().toString());
    }

    @Test
    void removesOutputsOlderThanTheRetention() throws Exception {
        var store = new McpOutputStore(dir);
        Path old = Path.of(store.write(new ToolFile("old.txt", null, new byte[] {1})));
        Files.setLastModifiedTime(old.getParent(), FileTime.fromMillis(System.currentTimeMillis() - 2 * 86_400_000L));

        Path fresh = Path.of(store.write(new ToolFile("new.txt", null, new byte[] {1})));

        assertFalse(Files.exists(old));
        assertTrue(Files.exists(fresh));
    }
}
