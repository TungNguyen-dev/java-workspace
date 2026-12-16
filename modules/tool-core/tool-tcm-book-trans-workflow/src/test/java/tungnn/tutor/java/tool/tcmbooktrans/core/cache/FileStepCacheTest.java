package tungnn.tutor.java.tool.tcmbooktrans.core.cache;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.CodeBlock;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.ListItem;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.OrderedList;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Paragraph;
import tungnn.tutor.java.tool.tcmbooktrans.core.Step;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.GateResult;
import tungnn.tutor.java.tool.textcorrection.CorrectionFix;

class FileStepCacheTest {

    @TempDir
    Path dir;

    @Test
    void shouldRestoreEveryBlockTypeExactly() {
        List<MarkdownBlock> blocks = List.of(
                new Heading(2, "title"),
                new Paragraph("1. looks like a list"),
                new CodeBlock("", "code"),
                new OrderedList(3, List.of(new ListItem(List.of(new Paragraph("item"))))));
        var entry = new CachedStep(
                blocks.stream().map(CachedBlock::of).toList(),
                new GateResult("translate", List.of(), List.of("ratio 1.0")),
                List.of("detail"),
                List.of("skipped"),
                2,
                List.of(new CorrectionFix(0, "a", "b")));
        var cache = new FileStepCache(dir);

        cache.save(Step.TRANSLATE_SEGMENTS, "key", entry);
        var restored = cache.find(Step.TRANSLATE_SEGMENTS, "key").orElseThrow();

        assertThat(restored).isEqualTo(entry);
        assertThat(restored.blocks().stream().map(CachedBlock::toBlock).toList())
                .isEqualTo(blocks);
    }

    @Test
    void shouldIgnoreABrokenEntry() throws IOException {
        var file = dir.resolve(Step.TRANSLATE_SEGMENTS.cliName()).resolve("key.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "not json");

        assertThat(new FileStepCache(dir).find(Step.TRANSLATE_SEGMENTS, "key")).isEmpty();
    }
}
