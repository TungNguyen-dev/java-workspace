package tungnn.tutor.java.tool.crawler.course;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CourseFileUtilsTest {

    @TempDir
    Path dir;

    @Test
    void readsUrlsSkippingBlankAndCommentLines() throws Exception {
        var file = dir.resolve("java-basics.txt");
        Files.writeString(file, "# intro\n  https://a.com  \n\nhttps://b.com\n");

        var course = CourseFileUtils.read(file);

        assertThat(course.name()).isEqualTo("java-basics");
        assertThat(course.urls()).containsExactly("https://a.com", "https://b.com");
    }

    @Test
    void rejectsMissingAndEmptyFiles() throws Exception {
        var empty = dir.resolve("empty.txt");
        Files.writeString(empty, "# only comment\n");

        assertThatThrownBy(() -> CourseFileUtils.read(dir.resolve("missing.txt")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Cannot read course file");
        assertThatThrownBy(() -> CourseFileUtils.read(empty))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Course file has no url");
    }
}
