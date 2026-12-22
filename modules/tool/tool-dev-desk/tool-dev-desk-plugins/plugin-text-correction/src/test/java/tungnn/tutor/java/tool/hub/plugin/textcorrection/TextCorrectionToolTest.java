package tungnn.tutor.java.tool.hub.plugin.textcorrection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.TextChat;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.textcorrection.TextCorrectionService;

class TextCorrectionToolTest {

    private static final ToolFile DOCUMENT =
            new ToolFile("book.md", "text/markdown", "# teh title".getBytes(StandardCharsets.UTF_8));

    private static TextCorrectionTool toolWith(TextChat chat) {
        return new TextCorrectionTool(
                new TextCorrectionService((spec, env) -> new ConfiguredChat(chat, 1, false, "fake")));
    }

    @Test
    void shouldReturnTheCorrectedMarkdown() throws ToolException {
        var tool = toolWith((system, user) -> user.replace("teh", "the"));

        var result = tool.execute(
                null,
                Map.of(
                        "file",
                        DOCUMENT,
                        "profile",
                        "EN_SPELLING",
                        "provider",
                        "deepseek",
                        "model",
                        "deepseek-v4-flash"));

        var file = (ToolFile) result.data();
        assertThat(file.filename()).isEqualTo("book.corrected.md");
        assertThat(new String(file.content(), StandardCharsets.UTF_8)).contains("# the title");
        assertThat(result.message()).contains("changed 1 blocks");
    }

    @Test
    void shouldZipTheReportWhenRequested() throws ToolException, IOException {
        var tool = toolWith((system, user) -> user.replace("teh", "the"));

        var result = tool.execute(
                null,
                Map.of(
                        "file",
                        DOCUMENT,
                        "profile",
                        "EN_SPELLING",
                        "provider",
                        "deepseek",
                        "model",
                        "deepseek-v4-flash",
                        "includeReport",
                        true));

        var names = new ArrayList<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(((ToolFile) result.data()).content()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        assertThat(names).containsExactly("book.corrected.md", "corrections.md");
    }

    @Test
    void shouldFailWhenEveryCallFails() {
        var tool = toolWith((system, user) -> {
            throw new IllegalStateException("no key");
        });

        assertThatThrownBy(() -> tool.execute(
                        null, Map.of("file", DOCUMENT, "provider", "deepseek", "model", "deepseek-v4-flash")))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Every LLM call failed: no key");
    }

    @Test
    void shouldReuseTheAnswersOfAnEarlierRun(@TempDir Path dir) throws ToolException {
        var calls = new AtomicInteger();
        var tool = toolWith((system, user) -> {
            calls.incrementAndGet();
            return user;
        });
        var ctx = new FixedToolContext(dir);
        Map<String, Object> input = Map.of("file", DOCUMENT, "provider", "deepseek", "model", "deepseek-v4-flash");

        tool.execute(ctx, input);
        tool.execute(ctx, input);

        assertThat(calls).hasValue(1);
    }

    private record FixedToolContext(Path dataDir) implements ToolContext {
        @Override
        public Logger logger() {
            return LoggerFactory.getLogger(TextCorrectionToolTest.class);
        }
    }

    @Test
    void shouldRejectAnUnsupportedFile() {
        var docx = new ToolFile("book.docx", null, new byte[0]);

        assertThatThrownBy(() -> new TextCorrectionTool().execute(null, Map.of("file", docx)))
                .isInstanceOf(ToolException.class)
                .hasMessageContaining("Unsupported file");
    }

    @Test
    void shouldOfferTheListedModels() {
        var model = new TextCorrectionTool()
                .params().stream()
                        .filter(p -> p.name().equals("model"))
                        .findFirst()
                        .orElseThrow();

        var provider = new TextCorrectionTool()
                .params().stream()
                        .filter(p -> p.name().equals("provider"))
                        .findFirst()
                        .orElseThrow();

        assertThat(model.type()).startsWith("enum:").contains("claude-sonnet-5.5", "deepseek-v4-flash");
        assertThat(provider.type()).contains("claude-chat", "deepseek").doesNotContain("claude-skill");
    }
}
