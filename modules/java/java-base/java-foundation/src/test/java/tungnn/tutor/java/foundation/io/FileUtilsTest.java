package tungnn.tutor.java.foundation.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileUtilsTest {

    @TempDir
    Path dir;

    @Test
    void writesCreatingParentsAndReadsBack() {
        var file = dir.resolve("a/b/note.txt");

        FileUtils.writeString(file, "Huế");
        FileUtils.appendString(file, "!");

        assertThat(FileUtils.readString(file)).isEqualTo("Huế!");
        assertThat(FileUtils.size(file)).isPositive();
    }

    @Test
    void readFailureNamesThePath() {
        var missing = dir.resolve("missing.txt");

        assertThatThrownBy(() -> FileUtils.readString(missing))
                .isInstanceOf(UncheckedIOException.class)
                .hasMessageContaining(missing.toString());
    }

    @Test
    void copiesAndDeletesDirectoriesRecursively() {
        var source = dir.resolve("src");
        FileUtils.writeString(source.resolve("x/one.txt"), "1");
        FileUtils.writeString(source.resolve("two.md"), "2");

        var target = dir.resolve("copy");
        FileUtils.copyDirectory(source, target);

        assertThat(FileUtils.readString(target.resolve("x/one.txt"))).isEqualTo("1");

        FileUtils.deleteRecursively(target);
        assertThat(Files.exists(target)).isFalse();
        FileUtils.deleteRecursively(target);
    }

    @Test
    void findsByExtensionOnFileNameOnly() {
        FileUtils.writeString(dir.resolve("keep.txt"), "x");
        FileUtils.writeString(dir.resolve("other.md"), "x");
        FileUtils.writeString(dir.resolve("sub.txt/inner.md"), "x");

        assertThat(FileUtils.findByExtension(dir, ".txt")).containsExactly(dir.resolve("keep.txt"));
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> FileUtils.findByExtension(dir, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> FileUtils.writeString(dir.resolve("n"), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void findsByWholeExtensionIgnoringCase(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("b.txt"), "");
        Files.writeString(dir.resolve("C.TXT"), "");
        Files.writeString(dir.resolve("attxt"), "");

        for (var extension : List.of("txt", ".txt")) {
            assertThat(FileUtils.findByExtension(dir, extension))
                    .extracting(path -> path.getFileName().toString())
                    .containsExactlyInAnyOrder("b.txt", "C.TXT");
        }
    }
}
