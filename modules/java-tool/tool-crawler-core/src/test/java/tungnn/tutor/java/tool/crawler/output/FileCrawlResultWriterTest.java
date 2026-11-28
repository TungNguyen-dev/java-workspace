package tungnn.tutor.java.tool.crawler.output;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tungnn.tutor.java.tool.crawler.core.WebCrawler;

class FileCrawlResultWriterTest {

    @TempDir
    Path out;

    @Test
    void inFolderWritesPrefixedFileInSubfolder() {
        var success = new WebCrawler.Result.Success("u", "Title", "body");

        new FileCrawlResultWriter(out).inFolder("course").write(success, "01 - ");

        assertThat(Files.exists(out.resolve("course").resolve("01 - Title.md"))).isTrue();
    }

    @Test
    void chainedInFolderWritesIntoNestedSubfolders() {
        var success = new WebCrawler.Result.Success("u", "Title", "body");

        new FileCrawlResultWriter(out)
                .inFolder("java")
                .inFolder("advanced")
                .inFolder("oop")
                .write(success, "01 - ");

        assertThat(Files.exists(out.resolve("java/advanced/oop/01 - Title.md"))).isTrue();
    }
}
