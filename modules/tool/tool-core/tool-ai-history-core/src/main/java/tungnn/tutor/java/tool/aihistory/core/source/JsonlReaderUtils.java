package tungnn.tutor.java.tool.aihistory.core.source;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.jackson.JsonMapperUtils;

public final class JsonlReaderUtils {

    private static final JsonMapper MAPPER = JsonMapperUtils.createJsonMapper();

    private JsonlReaderUtils() {}

    public static List<Path> findFiles(
            Path root, Predicate<Path> matches, Instant modifiedSince, Consumer<String> warnings) {
        var files = new ArrayList<Path>();
        if (!Files.isDirectory(root)) {
            return files;
        }
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                    // a file last written before the window cannot hold records inside it, whatever its name says
                    if (matches.test(file)
                            && !attributes.lastModifiedTime().toInstant().isBefore(modifiedSince)) {
                        files.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException e) {
                    warnings.accept("Cannot read " + file + ": " + e.getMessage());
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            warnings.accept("Cannot scan " + root + ": " + e.getMessage());
        }
        files.sort(null);
        return files;
    }

    public static void readLines(Path file, Consumer<JsonNode> records, Consumer<String> warnings) {
        // InputStreamReader replaces invalid bytes instead of failing on a half written line
        try (var reader =
                new BufferedReader(new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                var node = parse(line);
                if (node != null) {
                    records.accept(node);
                }
            }
        } catch (IOException e) {
            warnings.accept("Cannot read " + file + ": " + e.getMessage());
        }
    }

    public static JsonNode readDocument(Path file, Consumer<String> warnings) {
        try {
            return parse(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            warnings.accept("Cannot read " + file + ": " + e.getMessage());
            return null;
        }
    }

    static String text(JsonNode node, String field) {
        var value = node.path(field);
        return value.isString() ? value.stringValue() : null;
    }

    static Instant instant(JsonNode node, String field) {
        var value = node.path(field);
        if (value.isNumber()) {
            return Instant.ofEpochMilli(value.longValue());
        }
        if (!value.isString()) {
            return null;
        }
        try {
            return Instant.parse(value.stringValue());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static JsonNode parse(String json) {
        if (json.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readTree(json);
        } catch (JacksonException e) {
            return null;
        }
    }
}
