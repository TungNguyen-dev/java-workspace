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
        assertThat(course.folders()).isEmpty();
        assertThat(course.urls()).containsExactly("https://a.com", "https://b.com");
    }

    @Test
    void scanKeepsHierarchyInSortedOrder() throws Exception {
        Files.createDirectories(dir.resolve("java/advanced"));
        Files.writeString(dir.resolve("java/basics.txt"), "https://a.com\n");
        Files.writeString(dir.resolve("java/advanced/oop.txt"), "https://b.com\n");
        Files.writeString(dir.resolve("spring.txt"), "https://c.com\n");

        var courses = CourseFileUtils.scan(dir);

        assertThat(courses)
                .extracting(Course::folders, Course::name)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(java.util.List.of("java", "advanced"), "oop"),
                        org.assertj.core.groups.Tuple.tuple(java.util.List.of("java"), "basics"),
                        org.assertj.core.groups.Tuple.tuple(java.util.List.of(), "spring"));
    }

    @Test
    void scanSkipsHiddenAndNonTextFiles() throws Exception {
        Files.createDirectories(dir.resolve(".git"));
        Files.writeString(dir.resolve(".git/x.txt"), "https://x.com\n");
        Files.writeString(dir.resolve(".hidden.txt"), "https://x.com\n");
        Files.writeString(dir.resolve("README.md"), "https://x.com\n");
        Files.writeString(dir.resolve("ok.txt"), "https://a.com\n");

        assertThat(CourseFileUtils.scan(dir)).extracting(Course::name).containsExactly("ok");
    }

    @Test
    void scanRejectsMissingAndEmptyDirectories() {
        assertThatThrownBy(() -> CourseFileUtils.scan(dir.resolve("missing")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Spec directory not found");
        assertThatThrownBy(() -> CourseFileUtils.scan(dir))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("Spec directory has no course file");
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
