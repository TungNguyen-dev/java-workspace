package tungnn.tutor.java.tool.hub.plugin.crawler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tungnn.tutor.java.foundation.io.filesystem.FileNameUtils;
import tungnn.tutor.java.tool.crawler.course.Course;
import tungnn.tutor.java.tool.crawler.course.CourseFileUtils;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;

final class CrawlInputs {

    static final String MAX_URLS_ENV = "CRAWLER_MAX_URLS";
    static final int DEFAULT_MAX_URLS = 100;
    private static final String COURSE_EXTENSION = ".txt";

    record Plan(List<Course> courses, boolean flat) {

        int total() {
            return courses.stream().mapToInt(course -> course.urls().size()).sum();
        }
    }

    private CrawlInputs() {}

    static Plan read(String source, Map<String, Object> in) throws ToolException {
        Path work = null;
        try {
            rejectOtherSources(source, in);
            work = Files.createTempDirectory("web-crawl-input");
            var plan = switch (source) {
                case "urls" -> new Plan(List.of(new Course(List.of(), "", urlsOf(in.get("urls")))), true);
                case "course" -> new Plan(courseFiles(in.get("course"), work), false);
                case "spec" -> new Plan(specFolder(in.get("spec"), work), false);
                default -> throw new ToolException("Unknown source: " + source);
            };
            var maxUrls = maxUrls(System.getenv());
            if (plan.total() > maxUrls) {
                throw new ToolException("Too many URLs: " + plan.total() + " (maximum " + maxUrls + ")");
            }
            return plan;
        } catch (IOException e) {
            throw new ToolException("Cannot read the input: " + e.getMessage(), e);
        } finally {
            if (work != null) {
                CrawlerTool.deleteRecursively(work);
            }
        }
    }

    static int maxUrls(Map<String, String> env) throws ToolException {
        var raw = env.get(MAX_URLS_ENV);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_MAX_URLS;
        }
        try {
            var value = Integer.parseInt(raw.strip());
            if (value > 0) {
                return value;
            }
        } catch (NumberFormatException ignored) {
            // Reported below together with the non-positive case
        }
        throw new ToolException("Invalid value for " + MAX_URLS_ENV + ": '" + raw + "'");
    }

    private static void rejectOtherSources(String source, Map<String, Object> in) throws ToolException {
        for (var other : List.of("urls", "course", "spec")) {
            if (!other.equals(source) && isFilled(in.get(other))) {
                throw new ToolException("Source is set to '" + source + "' but the '" + other
                        + "' input is also filled. Change Source to '" + other + "' or clear that input.");
            }
        }
    }

    private static boolean isFilled(Object raw) {
        if (raw == null) {
            return false;
        }
        if (raw instanceof List<?> list) {
            return !list.isEmpty();
        }
        return !raw.toString().isBlank();
    }

    private static List<String> urlsOf(Object raw) throws ToolException {
        if (raw == null || raw.toString().isBlank()) {
            throw new ToolException("Please provide at least one URL.");
        }
        var urls = new LinkedHashSet<String>();
        for (var token : raw.toString().strip().split("\\s+")) {
            var lower = token.toLowerCase(Locale.ROOT);
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
                throw new ToolException("Invalid URL: " + token);
            }
            urls.add(token);
        }
        return List.copyOf(urls);
    }

    private static List<Course> courseFiles(Object raw, Path work) throws ToolException, IOException {
        var files = filesOf(raw, "course file");
        var stems = new HashSet<String>();
        var courses = new ArrayList<Course>();
        for (var file : files) {
            var name = baseName(file.filename());
            var safeName = FileNameUtils.sanitize(name);
            var stem = safeName.contains(".") ? safeName.substring(0, safeName.lastIndexOf('.')) : safeName;
            if (!stems.add(stem.toLowerCase(Locale.ROOT))) {
                throw new ToolException("Duplicate course file: " + name);
            }
            var path = work.resolve(safeName);
            Files.write(path, file.content());
            try {
                courses.add(CourseFileUtils.read(path));
            } catch (IllegalArgumentException e) {
                throw new ToolException("Invalid course file " + name + ": " + e.getMessage(), e);
            }
        }
        return List.copyOf(courses);
    }

    private static List<Course> specFolder(Object raw, Path work) throws ToolException, IOException {
        var files = filesOf(raw, "spec folder");
        var paths = new ArrayList<String>();
        for (var file : files) {
            paths.add(relativePath(file.filename()));
        }
        var root = work.resolve("spec");
        var scanRoot = commonFolder(paths) == null ? root : root.resolve(commonFolder(paths));
        Files.createDirectories(scanRoot);
        for (var i = 0; i < files.size(); i++) {
            var relative = paths.get(i);
            if (!relative.toLowerCase(Locale.ROOT).endsWith(COURSE_EXTENSION)) {
                continue;
            }
            var target = root.resolve(relative).normalize();
            if (!target.startsWith(root)) {
                throw new ToolException("Invalid file path: " + files.get(i).filename());
            }
            Files.createDirectories(target.getParent());
            Files.write(target, files.get(i).content());
        }
        try {
            return CourseFileUtils.scan(scanRoot);
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid spec folder: " + e.getMessage(), e);
        }
    }

    private static List<ToolFile> filesOf(Object raw, String label) throws ToolException {
        List<?> items = raw instanceof List<?> list ? list : raw == null ? List.of() : List.of(raw);
        if (items.isEmpty() || !items.stream().allMatch(item -> item instanceof ToolFile)) {
            throw new ToolException("Please choose at least one " + label + ".");
        }
        return items.stream().map(ToolFile.class::cast).toList();
    }

    private static String baseName(String filename) throws ToolException {
        var normalized = filename == null ? "" : filename.replace('\\', '/');
        var name = normalized.substring(normalized.lastIndexOf('/') + 1).strip();
        if (name.isEmpty()) {
            throw new ToolException("Invalid file name: " + filename);
        }
        return name;
    }

    private static String relativePath(String filename) throws ToolException {
        var normalized = filename == null ? "" : filename.replace('\\', '/').strip();
        if (normalized.isEmpty() || normalized.startsWith("/")) {
            throw new ToolException("Invalid file path: " + filename);
        }
        var segments = new ArrayList<String>();
        for (var segment : normalized.split("/")) {
            if (segment.equals("..")) {
                throw new ToolException("Invalid file path: " + filename);
            }
            if (!segment.isEmpty() && !segment.equals(".")) {
                segments.add(segment);
            }
        }
        if (segments.isEmpty()) {
            throw new ToolException("Invalid file path: " + filename);
        }
        return String.join("/", segments);
    }

    private static String commonFolder(List<String> paths) {
        // The browser prefixes every path with the picked folder's name, which is not part of the course hierarchy
        String first = null;
        for (var path : paths) {
            var slash = path.indexOf('/');
            if (slash < 0) {
                return null;
            }
            var head = path.substring(0, slash);
            if (first == null) {
                first = head;
            } else if (!first.equals(head)) {
                return null;
            }
        }
        return first;
    }
}
