package tungnn.tutor.java.tool.crawler.output;

import java.util.ArrayList;
import java.util.List;
import tungnn.tutor.java.obsidian.note.Frontmatter;

public final class WebClipUtils {

    private static final String FRONTMATTER_DELIMITER = "---";
    private static final String REFERENCES_HEADING = "## References";
    private static final String FORBIDDEN_NAME_CHARS = "[\\[\\]#^|\\\\/:*?\"<>]";
    private static final String DEFAULT_NAME = "Untitled";
    private static final int MAX_NAME_LENGTH = 150;

    private WebClipUtils() {}

    public static String render(String resolvedTemplate, String title, String url, String content) {
        var lines = new ArrayList<>(resolvedTemplate.lines().toList());
        setProperty(lines, "title", title);
        setProperty(lines, "source", url);

        // The heading is located in the template before content is inserted, so a "## References" inside the crawled
        // content is never mistaken for it
        var referencesIndex = -1;
        for (var i = 0; i < lines.size(); i++) {
            if (lines.get(i).strip().equals(REFERENCES_HEADING)) {
                referencesIndex = i;
                break;
            }
        }

        var link = "- [%s](%s)".formatted(title.replace("[", "\\[").replace("]", "\\]"), url);
        var sb = new StringBuilder();
        var head = referencesIndex < 0 ? lines : lines.subList(0, referencesIndex);
        head.forEach(line -> sb.append(line).append('\n'));
        sb.append(content.strip()).append("\n\n");
        sb.append(REFERENCES_HEADING).append("\n\n").append(link).append('\n');
        if (referencesIndex >= 0) {
            lines.subList(referencesIndex + 1, lines.size())
                    .forEach(line -> sb.append(line).append('\n'));
        }
        return sb.toString();
    }

    private static void setProperty(List<String> lines, String key, String value) {
        for (var i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            if (i > 0 && line.strip().equals(FRONTMATTER_DELIMITER)) {
                return;
            }
            if (line.startsWith(key + ":")) {
                lines.set(i, key + ": " + Frontmatter.yamlValue(value));
                return;
            }
        }
    }

    public static String noteName(String title) {
        if (title == null) {
            return DEFAULT_NAME;
        }
        var name = title.replaceAll(FORBIDDEN_NAME_CHARS, " ")
                .replaceAll("\\s+", " ")
                .strip();
        if (name.length() > MAX_NAME_LENGTH) {
            name = name.substring(0, MAX_NAME_LENGTH).strip();
        }
        name = name.replaceAll("^\\.+|\\.+$", "").strip();
        return name.isEmpty() ? DEFAULT_NAME : name;
    }
}
