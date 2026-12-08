package tungnn.tutor.java.tool.todo.core.vault;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.todo.core.parse.TaskLineParser;

class VaultScannerTest {

    @TempDir
    Path vault;

    private void write(String path, String content) throws IOException {
        var file = vault.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private VaultScanner scanner(Path root, String... excludes) {
        return new VaultScanner(root, List.of(excludes), new TaskLineParser(null), new MarkdownFileStore());
    }

    @Test
    void shouldSkipFencedHiddenExcludedAndNonMarkdownContent() throws IOException {
        write("a.md", "- [ ] first\n```\n- [ ] in code\n```\n- [ ] second\n");
        write(".trash/old.md", "- [ ] hidden\n");
        write("templates/t.md", "- [ ] excluded\n");
        write("templates-keep/k.md", "- [ ] kept\n");
        write("notes.txt", "- [ ] text file\n");

        assertThat(scanner(vault, "templates").scan())
                .extracting(task -> task.ref().path() + ":" + task.ref().line())
                .containsExactly("a.md:1", "a.md:5", "templates-keep/k.md:1");
    }

    @Test
    void shouldRejectAMissingVault() {
        assertThatThrownBy(() -> scanner(vault.resolve("missing")).scan())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Vault directory does not exist");
    }

    @Test
    void shouldKeepWindowsLineEndingsAndTheTrailingNewlineOnRewrite() throws IOException {
        write("w.md", "one\r\ntwo\r\n");
        var store = new MarkdownFileStore();

        store.write(vault.resolve("w.md"), store.read(vault.resolve("w.md")));

        assertThat(Files.readString(vault.resolve("w.md"))).isEqualTo("one\r\ntwo\r\n");
        try (var files = Files.list(vault)) {
            assertThat(files).containsExactly(vault.resolve("w.md"));
        }
    }
}
