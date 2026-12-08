package tungnn.tutor.java.tool.doctrans.core.translator.document;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public enum DocumentFormat {
    DOCX(Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")),
    XLSX(Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")),
    PPTX(Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation")),
    MARKDOWN(
            Map.entry("md", "text/markdown; charset=UTF-8"),
            Map.entry("markdown", "text/markdown; charset=UTF-8"),
            Map.entry("txt", "text/plain; charset=UTF-8"));

    private final Map<String, String> contentTypes = new LinkedHashMap<>();

    @SafeVarargs
    DocumentFormat(Map.Entry<String, String>... entries) {
        for (var entry : entries) {
            contentTypes.put(entry.getKey(), entry.getValue());
        }
    }

    public static List<String> supportedExtensions() {
        return Arrays.stream(values())
                .flatMap(format -> format.contentTypes.keySet().stream())
                .toList();
    }

    public static Optional<DocumentFormat> fromExtension(String extension) {
        var normalized = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(format -> format.contentTypes.containsKey(normalized))
                .findFirst();
    }

    public static Optional<DocumentFormat> fromFileName(String fileName) {
        return fromExtension(extensionOf(fileName));
    }

    public static Optional<String> contentTypeOf(String fileName) {
        var extension = extensionOf(fileName);
        return fromExtension(extension).map(format -> format.contentTypes.get(extension));
    }

    private static String extensionOf(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
