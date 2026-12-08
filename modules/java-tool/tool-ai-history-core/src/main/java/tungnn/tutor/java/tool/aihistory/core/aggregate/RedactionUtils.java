package tungnn.tutor.java.tool.aihistory.core.aggregate;

import java.util.List;
import java.util.regex.Pattern;

public final class RedactionUtils {

    private static final String MASK = "[redacted]";

    private static final List<Pattern> SECRETS = List.of(
            Pattern.compile("\\b(?:sk|rk)-[A-Za-z0-9_-]{16,}"),
            Pattern.compile("\\bgh[pousr]_[A-Za-z0-9]{20,}|\\bgithub_pat_\\w{20,}"),
            Pattern.compile("\\bAKIA[0-9A-Z]{16}"),
            Pattern.compile("\\bAIza[0-9A-Za-z_-]{30,}"),
            Pattern.compile("\\beyJ[\\w-]{10,}\\.[\\w-]{10,}\\.[\\w-]{5,}"),
            Pattern.compile("(?i)\\bbearer\\s+[A-Za-z0-9._~+/-]{16,}=*"),
            Pattern.compile("(?<=://)[^/\\s:@]+:[^/\\s@]+(?=@)"));

    private static final Pattern ASSIGNMENT =
            Pattern.compile("(?i)((?:password|passwd|secret|token|api[_-]?key)[\"']?\\s*[=:]\\s*)[^\\s,;]+");

    private RedactionUtils() {}

    public static String redact(String text) {
        var result = text;
        for (var secret : SECRETS) {
            result = secret.matcher(result).replaceAll(MASK);
        }
        return ASSIGNMENT.matcher(result).replaceAll("$1" + MASK);
    }
}
