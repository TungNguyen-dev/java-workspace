package tungnn.tutor.java.foundation.io;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DirectoryTreeUtilsTest {

    @TempDir
    Path dir;

    @Test
    void listsDirectoriesFirstAndSkipsExcludedNames() throws Exception {
        Files.createDirectories(dir.resolve("src/main"));
        Files.createDirectories(dir.resolve("target"));
        Files.writeString(dir.resolve("b.txt"), "");
        Files.writeString(dir.resolve("A.txt"), "");

        var lines = DirectoryTreeUtils.buildTree(dir).lines().toList();

        assertThat(lines)
                .containsExactly(dir.getFileName() + "/", "├── src/", "│  └── main/", "├── A.txt", "└── b.txt");
    }

    @Test
    void excludeNamesAreCaseInsensitive() throws Exception {
        Files.createDirectories(dir.resolve("Cache"));
        Files.writeString(dir.resolve("keep.txt"), "");

        assertThat(DirectoryTreeUtils.buildTree(dir, Set.of("cache"))).doesNotContain("Cache");
    }

    @Test
    void rejectsMissingDirectory() {
        assertThatThrownBy(() -> DirectoryTreeUtils.buildTree(dir.resolve("none")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
