package tungnn.tutor.java.tool.crawler.course;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CourseFileUtils {

    private CourseFileUtils() {}

    public static Course read(Path file) {
        try (var lines = Files.lines(file)) {
            var urls = lines.map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .toList();
            if (urls.isEmpty()) {
                throw new IllegalArgumentException("Course file has no url: " + file);
            }
            return new Course(nameOf(file), urls);
        } catch (IOException | UncheckedIOException e) {
            throw new IllegalArgumentException("Cannot read course file: " + file, e);
        }
    }

    private static String nameOf(Path file) {
        var name = file.getFileName().toString();
        var dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
