package tungnn.tutor.java.foundation.string;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class StringUtils {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern WORD_BOUNDARY =
            Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+|(?<=[\\p{Ll}\\p{N}])(?=\\p{Lu})|(?<=\\p{Lu})(?=\\p{Lu}\\p{Ll})");

    private StringUtils() {}

    public static boolean isEmpty(CharSequence text) {
        return text == null || text.isEmpty();
    }

    public static boolean isBlank(CharSequence text) {
        return text == null || text.toString().isBlank();
    }

    public static boolean isNotBlank(CharSequence text) {
        return !isBlank(text);
    }

    public static String defaultIfBlank(String text, String defaultValue) {
        return isBlank(text) ? defaultValue : text;
    }

    public static String trimToNull(String text) {
        return isBlank(text) ? null : text.strip();
    }

    public static String trimToEmpty(String text) {
        return text == null ? "" : text.strip();
    }

    public static String truncate(String text, int maxLength, String ellipsis) {
        Objects.requireNonNull(ellipsis, "ellipsis must not be null");
        int ellipsisLength = ellipsis.codePointCount(0, ellipsis.length());
        if (text == null || text.codePointCount(0, text.length()) <= maxLength) {
            return text;
        }
        if (maxLength < ellipsisLength) {
            throw new IllegalArgumentException("maxLength must not be shorter than the ellipsis");
        }
        // Cut on code point boundaries so surrogate pairs are never split
        return text.substring(0, text.offsetByCodePoints(0, maxLength - ellipsisLength)) + ellipsis;
    }

    public static String capitalize(String text) {
        if (isEmpty(text)) {
            return text;
        }
        int first = text.codePointAt(0);
        return Character.toString(Character.toTitleCase(first)) + text.substring(Character.charCount(first));
    }

    public static String uncapitalize(String text) {
        if (isEmpty(text)) {
            return text;
        }
        int first = text.codePointAt(0);
        return Character.toString(Character.toLowerCase(first)) + text.substring(Character.charCount(first));
    }

    public static String padLeft(String text, int length, char pad) {
        Objects.requireNonNull(text, "text must not be null");
        return String.valueOf(pad).repeat(Math.max(length - text.length(), 0)) + text;
    }

    public static String padRight(String text, int length, char pad) {
        Objects.requireNonNull(text, "text must not be null");
        return text + String.valueOf(pad).repeat(Math.max(length - text.length(), 0));
    }

    public static String removeDiacritics(String text) {
        if (text == null) {
            return null;
        }
        var stripped = DIACRITICS
                .matcher(Normalizer.normalize(text, Normalizer.Form.NFD))
                .replaceAll("");
        // 'đ' has no canonical decomposition, so NFD leaves it untouched
        return Normalizer.normalize(stripped, Normalizer.Form.NFC)
                .replace('đ', 'd')
                .replace('Đ', 'D');
    }

    public static String toSnakeCase(String text) {
        return String.join("_", lowerWords(text));
    }

    public static String toKebabCase(String text) {
        return String.join("-", lowerWords(text));
    }

    public static String toCamelCase(String text) {
        var words = lowerWords(text);
        return words.isEmpty()
                ? ""
                : words.getFirst()
                        + words.stream().skip(1).map(StringUtils::capitalize).collect(Collectors.joining());
    }

    private static List<String> lowerWords(String text) {
        Objects.requireNonNull(text, "text must not be null");
        var words = new ArrayList<String>();
        for (var word : WORD_BOUNDARY.split(Normalizer.normalize(text, Normalizer.Form.NFC))) {
            if (!word.isEmpty()) {
                words.add(word.toLowerCase(Locale.ROOT));
            }
        }
        return words;
    }

    public static String join(CharSequence delimiter, Iterable<?> values) {
        Objects.requireNonNull(delimiter, "delimiter must not be null");
        var joiner = new StringJoiner(delimiter);
        if (values != null) {
            for (var value : values) {
                if (value != null) {
                    joiner.add(value.toString());
                }
            }
        }
        return joiner.toString();
    }

    public static int countMatches(String text, String part) {
        if (isEmpty(text) || isEmpty(part)) {
            return 0;
        }
        int count = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + part.length())) {
            count++;
        }
        return count;
    }

    public static String reverse(String text) {
        // StringBuilder.reverse keeps surrogate pairs in order
        return text == null ? null : new StringBuilder(text).reverse().toString();
    }
}
