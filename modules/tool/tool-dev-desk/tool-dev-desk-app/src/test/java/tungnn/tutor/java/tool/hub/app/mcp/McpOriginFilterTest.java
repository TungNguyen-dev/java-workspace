package tungnn.tutor.java.tool.hub.app.mcp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class McpOriginFilterTest {
    @Test
    void allowsClientsWithoutOriginAndLoopbackOrigins() {
        assertTrue(McpOriginFilter.allowed(null));
        assertTrue(McpOriginFilter.allowed("http://localhost:8080"));
        assertTrue(McpOriginFilter.allowed("http://127.0.0.1:8080"));
        assertTrue(McpOriginFilter.allowed("http://[::1]:8080"));
    }

    @Test
    void rejectsForeignAndMalformedOrigins() {
        assertFalse(McpOriginFilter.allowed("https://evil.example"));
        assertFalse(McpOriginFilter.allowed("http://localhost.evil.example"));
        assertFalse(McpOriginFilter.allowed("null"));
        assertFalse(McpOriginFilter.allowed("ht tp://bad"));
    }
}
