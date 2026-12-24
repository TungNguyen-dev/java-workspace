package tungnn.tutor.java.foundation.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZipUtilsTest {

    @TempDir
    Path temp;

    private Path sourceWithFile() throws IOException {
        var source = Files.createDirectories(temp.resolve("src/sub"));
        Files.writeString(source.resolve("a.txt"), "a");
        return source;
    }

    private static List<String> entries(Path zip) throws IOException {
        try (var file = new ZipFile(zip.toFile())) {
            return file.stream().map(ZipEntry::getName).sorted().toList();
        }
    }

    @Test
    void writesTheArchiveNextToADirectoryGivenWithADotSuffix() throws IOException {
        var source = sourceWithFile();

        var zip = ZipUtils.zipDirectory(source.resolve("."));

        assertThat(zip).isEqualTo(source.resolveSibling("sub.zip"));
        assertThat(entries(zip)).containsExactly("a.txt");
    }

    @Test
    void skipsDirectoryLinksAndCopiesFileLinks() throws IOException {
        var source = sourceWithFile();
        var other = Files.createDirectory(temp.resolve("other"));
        Files.createSymbolicLink(source.resolve("dir-link"), other);
        Files.createSymbolicLink(source.resolve("file-link"), source.resolve("a.txt"));

        assertThat(entries(ZipUtils.zipDirectory(source))).containsExactly("a.txt", "file-link");
    }

    @Test
    void removesThePartialArchiveWhenAFileCannotBeRead() throws IOException {
        var source = sourceWithFile();
        var locked = Files.writeString(source.resolve("locked.txt"), "x");
        Files.setPosixFilePermissions(locked, Set.of());

        assertThatThrownBy(() -> ZipUtils.zipDirectory(source)).isInstanceOf(UncheckedIOException.class);
        assertThat(source.resolveSibling("sub.zip")).doesNotExist();
    }

    @Test
    void appliesExcludeGlobs() throws IOException {
        var source = sourceWithFile();
        Files.writeString(source.resolve("b.log"), "b");

        assertThat(entries(ZipUtils.zipDirectory(source, List.of("*.log")))).containsExactly("a.txt");
    }

    @Test
    void rejectsAPathThatIsNotADirectory() {
        assertThatThrownBy(() -> ZipUtils.zipDirectory(temp.resolve("missing")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
