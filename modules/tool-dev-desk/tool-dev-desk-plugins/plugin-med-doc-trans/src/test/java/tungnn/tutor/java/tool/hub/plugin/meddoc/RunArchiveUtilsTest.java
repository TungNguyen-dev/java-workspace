package tungnn.tutor.java.tool.hub.plugin.meddoc;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunArchiveUtilsTest {

    @Test
    void shouldZipNestedFilesWithRelativeNames(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("report.md"), "report");
        Files.createDirectories(dir.resolve("sub"));
        Files.writeString(dir.resolve("sub/01_load.md"), "load");

        var names = new ArrayList<String>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(RunArchiveUtils.zip(dir)))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                names.add(e.getName());
            }
        }

        assertThat(names).containsExactlyInAnyOrder("report.md", "sub/01_load.md");
    }
}
