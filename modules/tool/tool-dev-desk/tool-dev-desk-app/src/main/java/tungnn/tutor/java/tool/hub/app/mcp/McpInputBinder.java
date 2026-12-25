package tungnn.tutor.java.tool.hub.app.mcp;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.Widget;

public final class McpInputBinder {
    static final long MAX_FILE_BYTES = 20L * 1024 * 1024;
    static final int MAX_FOLDER_FILES = 1000;

    private McpInputBinder() {}

    public record Bound(Map<String, Object> input, Map<String, String> values, List<String> errors) {}

    public static Bound bind(List<FieldView> fields, Map<String, Object> args) {
        Map<String, Object> input = new LinkedHashMap<>();
        Map<String, String> values = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        for (FieldView field : fields) {
            if (!isShown(field, fields, args)) continue;
            String name = field.name();
            Object arg = args.get(name);
            if (field.widget() == Widget.CHECKBOX) {
                boolean on = field.locked()
                        || (arg == null ? isTruthy(field.defaultValue()) : isTruthy(String.valueOf(arg)));
                input.put(name, on);
                values.put(name, String.valueOf(on));
            } else if (field.widget() == Widget.FILE) {
                bindFiles(field, arg, input, values, errors);
            } else {
                bindScalar(field, arg, args, input, values, errors);
            }
        }
        return new Bound(input, values, errors);
    }

    private static void bindScalar(
            FieldView field,
            Object arg,
            Map<String, Object> args,
            Map<String, Object> input,
            Map<String, String> values,
            List<String> errors) {
        String name = field.name();
        String raw = arg == null ? field.defaultValue() : String.valueOf(arg);
        if (raw == null || raw.isBlank()) {
            if (field.required()) errors.add(name + ": must not be empty");
            return;
        }
        values.put(name, raw);
        switch (field.widget()) {
            case NUMBER -> {
                try {
                    input.put(name, new BigDecimal(raw.trim()));
                } catch (NumberFormatException e) {
                    errors.add(name + ": must be a number");
                }
            }
            case SELECT -> {
                var controller = field.optionsBy() == null ? null : args.get(field.optionsBy());
                var allowed = field.allowedOptions(controller);
                if (!field.options().contains(raw))
                    errors.add(name + ": invalid value '" + raw + "', expected one of " + field.options());
                else if (allowed.isPresent() && !allowed.get().contains(raw))
                    errors.add(name + ": '" + raw + "' is not available for " + field.optionsBy() + " '" + controller
                            + "', expected one of " + allowed.get());
                else input.put(name, raw);
            }
            default -> input.put(name, raw);
        }
    }

    private static void bindFiles(
            FieldView field, Object arg, Map<String, Object> input, Map<String, String> values, List<String> errors) {
        String name = field.name();
        List<String> paths = pathsOf(arg);
        if (paths.isEmpty()) {
            if (field.required()) errors.add(name + ": a path is required");
            return;
        }
        values.put(name, String.join(", ", paths));
        try {
            List<ToolFile> files = new ArrayList<>();
            for (String path : field.multiple() ? paths : paths.subList(0, 1)) {
                if (field.directory()) files.addAll(readDirectory(Path.of(path)));
                else
                    files.add(
                            readFile(Path.of(path), Path.of(path).getFileName().toString()));
            }
            input.put(name, field.multiple() ? List.copyOf(files) : files.getFirst());
        } catch (IOException | RuntimeException e) {
            errors.add(name + ": " + e.getMessage());
        }
    }

    private static List<String> pathsOf(Object arg) {
        if (arg == null) return List.of();
        if (arg instanceof Iterable<?> items) {
            List<String> paths = new ArrayList<>();
            items.forEach(item -> {
                if (item != null && !String.valueOf(item).isBlank())
                    paths.add(String.valueOf(item).trim());
            });
            return paths;
        }
        String single = String.valueOf(arg).trim();
        return single.isEmpty() ? List.of() : List.of(single);
    }

    private static List<ToolFile> readDirectory(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) throw new IOException("not a directory: " + dir);
        List<Path> found;
        try (Stream<Path> walk = Files.walk(dir)) {
            found = walk.filter(Files::isRegularFile).sorted().toList();
        }
        if (found.size() > MAX_FOLDER_FILES) {
            throw new IOException("too many files in " + dir + " (limit " + MAX_FOLDER_FILES + ")");
        }
        List<ToolFile> files = new ArrayList<>();
        for (Path file : found) {
            files.add(readFile(file, dir.relativize(file).toString().replace('\\', '/')));
        }
        return files;
    }

    private static ToolFile readFile(Path file, String filename) throws IOException {
        if (!Files.isRegularFile(file)) throw new IOException("not a file: " + file);
        if (Files.size(file) > MAX_FILE_BYTES) {
            throw new IOException(file + " is larger than " + MAX_FILE_BYTES / (1024 * 1024) + " MB");
        }
        return new ToolFile(filename, Files.probeContentType(file), Files.readAllBytes(file));
    }

    private static boolean isShown(FieldView field, List<FieldView> fields, Map<String, Object> args) {
        String condition = field.visibleWhen();
        if (condition == null) return true;
        String name = ParamSpec.controllerOf(condition);
        for (FieldView controller : fields) {
            if (!controller.name().equals(name)) continue;
            Object arg = args.get(name);
            Object value = controller.widget() == Widget.CHECKBOX
                    ? (Object) (arg == null ? isTruthy(controller.defaultValue()) : isTruthy(String.valueOf(arg)))
                    : arg == null ? controller.defaultValue() : String.valueOf(arg);
            return ParamSpec.matches(condition, value);
        }
        return true;
    }

    private static boolean isTruthy(String v) {
        return v != null && (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("on"));
    }
}
