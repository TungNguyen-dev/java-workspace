package tungnn.tutor.java.embedding.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentLoaderTest {
    @TempDir
    Path dir;

    @Test
    void shouldLoadMarkdownWithSourceMetadata() throws Exception {
        var file = Files.writeString(dir.resolve("note.md"), "# Title\n\nSome text about dosage.\n");

        var documents = new DocumentLoader().load(file);

        assertThat(documents).isNotEmpty();
        assertThat(documents.getFirst().getMetadata())
                .containsEntry(DocumentLoader.SOURCE, DocumentLoader.sourceOf(file))
                .containsEntry(DocumentLoader.FILE_NAME, "note.md")
                .containsKey(DocumentLoader.INGESTED_AT);
    }

    @Test
    void shouldLoadPlainText() throws Exception {
        var file = Files.writeString(dir.resolve("a.txt"), "hello world");

        var documents = new DocumentLoader().load(file);

        assertThat(documents).hasSize(1);
        assertThat(documents.getFirst().getText()).contains("hello world");
    }
}
