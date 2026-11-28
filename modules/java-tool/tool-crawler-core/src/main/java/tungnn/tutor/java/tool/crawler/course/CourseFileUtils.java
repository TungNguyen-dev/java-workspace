package tungnn.tutor.java.tool.crawler.course;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CourseFileUtils {

    private static final String COURSE_EXTENSION = ".txt";

    private CourseFileUtils() {}

    public static Course read(Path file) {
        return read(file, List.of());
    }

    public static List<Course> scan(Path dir) {
        if (!Files.isDirectory(dir)) {
            throw new IllegalArgumentException("Spec directory not found: " + dir);
        }
        List<Path> files;
        try (var paths = Files.walk(dir)) {
            files = paths.filter(Files::isRegularFile)
                    .filter(file -> isCourseFile(dir.relativize(file)))
                    .sorted()
                    .toList();
        } catch (IOException | UncheckedIOException e) {
            throw new IllegalArgumentException("Cannot read spec directory: " + dir, e);
        }
        if (files.isEmpty()) {
            throw new IllegalArgumentException("Spec directory has no course file: " + dir);
        }
        return files.stream()
                .map(file -> read(file, foldersOf(dir.relativize(file))))
                .toList();
    }

    private static Course read(Path file, List<String> folders) {
        try (var lines = Files.lines(file)) {
            var urls = lines.map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .toList();
            if (urls.isEmpty()) {
                throw new IllegalArgumentException("Course file has no url: " + file);
            }
            return new Course(folders, nameOf(file), urls);
        } catch (IOException | UncheckedIOException e) {
            throw new IllegalArgumentException("Cannot read course file: " + file, e);
        }
    }

    private static boolean isCourseFile(Path relative) {
        for (var part : relative) {
            if (part.toString().startsWith(".")) {
                return false;
            }
        }
        return relative.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(COURSE_EXTENSION);
    }

    private static List<String> foldersOf(Path relative) {
        var folders = new ArrayList<String>();
        var parent = relative.getParent();
        if (parent != null) {
            parent.forEach(part -> folders.add(part.toString()));
        }
        return List.copyOf(folders);
    }

    private static String nameOf(Path file) {
        var name = file.getFileName().toString();
        var dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
