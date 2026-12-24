package tungnn.tutor.java.tool.citationcheck.reference;

import java.util.Locale;
import java.util.regex.Pattern;

public final class DoiUtils {

    private static final Pattern DOI = Pattern.compile("10\\.\\d{4,9}/\\S+", Pattern.CASE_INSENSITIVE);
    private static final Pattern URL = Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOI_LABEL = Pattern.compile("\\bdoi\\s*:?\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern TRAILING = Pattern.compile("[.,;:)\\]>}\"']+$");

    private DoiUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static String findDoi(String text) {
        if (text == null) {
            return null;
        }
        var matcher = DOI.matcher(text);
        return matcher.find() ? trimTrailing(matcher.group()) : null;
    }

    public static String findUrl(String text) {
        if (text == null) {
            return null;
        }
        var matcher = URL.matcher(text);
        while (matcher.find()) {
            var url = trimTrailing(matcher.group());
            if (!isDoiUrl(url)) {
                return url;
            }
        }
        return null;
    }

    public static boolean isDoiUrl(String url) {
        var lower = url.toLowerCase(Locale.ROOT);
        return lower.contains("//doi.org/") || lower.contains("//dx.doi.org/");
    }

    public static String stripLinks(String text) {
        var withoutUrls = URL.matcher(text).replaceAll(" ");
        var withoutDois = DOI.matcher(withoutUrls).replaceAll(" ");
        return DOI_LABEL
                .matcher(withoutDois)
                .replaceAll(" ")
                .replaceAll("\\s+", " ")
                .strip();
    }

    private static String trimTrailing(String value) {
        return TRAILING.matcher(value).replaceFirst("");
    }
}
