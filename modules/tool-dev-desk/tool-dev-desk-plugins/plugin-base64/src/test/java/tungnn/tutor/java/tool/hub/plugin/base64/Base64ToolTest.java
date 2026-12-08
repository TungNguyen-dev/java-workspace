package tungnn.tutor.java.tool.hub.plugin.base64;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.ToolResult;

class Base64ToolTest {

    private final Base64Plugin.Base64Tool tool = new Base64Plugin.Base64Tool();

    private ToolResult run(String mode, String text) throws Exception {
        return tool.execute(null, Map.of("mode", mode, "text", text));
    }

    @Test
    void shouldEncodeWithUnixNewlines() throws Exception {
        assertThat(run("encode", "a\r\nb").data()).isEqualTo("YQpi");
    }

    @Test
    void shouldDecodeUtf8AndIgnoreWhitespace() throws Exception {
        assertThat(run("decode", "eGluIGNo\n w6Bv").data()).isEqualTo("xin chào");
    }

    @Test
    void shouldFailOnInvalidInput() throws Exception {
        assertThat(run("decode", "%%%").message()).isEqualTo("Invalid Base64 string");
        assertThat(run("rot13", "a").message()).isEqualTo("Invalid mode");
        assertThat(tool.execute(null, Map.of("mode", "encode")).success()).isFalse();
    }
}
