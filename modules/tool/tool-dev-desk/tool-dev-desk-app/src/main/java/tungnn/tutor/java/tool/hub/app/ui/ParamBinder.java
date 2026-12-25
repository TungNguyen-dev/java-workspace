package tungnn.tutor.java.tool.hub.app.ui;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.Widget;

public final class ParamBinder {
    private ParamBinder() {}

    public static BindResult bind(
            List<FieldView> fields, Map<String, String> params, Map<String, List<MultipartFile>> files) {
        Map<String, Object> input = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldView f : fields) {
            if (!isShown(f, fields, params)) continue;
            String name = f.name();
            if (f.widget() == Widget.CHECKBOX) {
                // a locked checkbox is disabled in the form, so the browser sends nothing for it
                input.put(name, f.locked() || isTruthy(params.get(name)));
                continue;
            }
            if (f.widget() == Widget.FILE) {
                bindFiles(f, files == null ? null : files.get(name), input, errors);
                continue;
            }
            String raw = params.get(name);
            if (raw == null || raw.isBlank()) {
                if (f.required()) {
                    errors.put(name, "Must not be empty");
                } else if (f.defaultValue() != null && params.containsKey(name)) {
                    // tells a pre-filled field the user cleared apart from one that was never sent
                    input.put(name, null);
                }
                continue;
            }
            switch (f.widget()) {
                case NUMBER -> {
                    try {
                        input.put(name, new BigDecimal(raw.trim()));
                    } catch (NumberFormatException e) {
                        errors.put(name, "Must be a number");
                    }
                }
                case SELECT -> {
                    var allowed = f.allowedOptions(f.optionsBy() == null ? null : params.get(f.optionsBy()));
                    if (!f.options().contains(raw)) errors.put(name, "Invalid value: " + raw);
                    else if (allowed.isPresent() && !allowed.get().contains(raw))
                        errors.put(
                                name,
                                "'" + raw + "' is not available for " + f.optionsBy() + " '" + params.get(f.optionsBy())
                                        + "'");
                    else input.put(name, raw);
                }
                default -> input.put(name, raw);
            }
        }
        return new BindResult(input, errors);
    }

    private static boolean isShown(FieldView field, List<FieldView> fields, Map<String, String> params) {
        String condition = field.visibleWhen();
        if (condition == null) return true;
        String name = ParamSpec.controllerOf(condition);
        for (FieldView controller : fields) {
            if (!controller.name().equals(name)) continue;
            Object value = controller.widget() == Widget.CHECKBOX
                    ? (Object) isTruthy(params.get(name))
                    : params.getOrDefault(name, controller.defaultValue());
            return ParamSpec.matches(condition, value);
        }
        return true;
    }

    private static void bindFiles(
            FieldView field, List<MultipartFile> parts, Map<String, Object> input, Map<String, String> errors) {
        // browsers send one nameless empty part when nothing was chosen
        var chosen = parts == null
                ? List.<MultipartFile>of()
                : parts.stream()
                        .filter(part -> !part.isEmpty() || (field.multiple() && hasName(part)))
                        .toList();
        if (chosen.isEmpty()) {
            if (field.required()) {
                errors.put(field.name(), field.multiple() ? "Please choose at least one file" : "Please choose a file");
            }
            return;
        }
        try {
            var uploads = new ArrayList<ToolFile>();
            for (var part : field.multiple() ? chosen : chosen.subList(0, 1)) {
                uploads.add(new ToolFile(part.getOriginalFilename(), part.getContentType(), part.getBytes()));
            }
            input.put(field.name(), field.multiple() ? List.copyOf(uploads) : uploads.getFirst());
        } catch (IOException e) {
            errors.put(field.name(), "Unable to read file: " + e.getMessage());
        }
    }

    private static boolean hasName(MultipartFile part) {
        return part.getOriginalFilename() != null && !part.getOriginalFilename().isBlank();
    }

    static boolean isTruthy(String v) {
        return v != null && (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("on"));
    }
}
