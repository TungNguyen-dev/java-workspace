package tungnn.tutor.java.foundation.regex;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RegexUtils {

    private static final Map<String, Pattern> PATTERNS = new ConcurrentHashMap<>();

    private RegexUtils() {}

    public static Pattern pattern(String regex) {
        Objects.requireNonNull(regex, "regex must not be null");
        // The cache is unbounded on purpose: regexes are expected to be constants, not user input
        return PATTERNS.computeIfAbsent(regex, Pattern::compile);
    }

    public static boolean matches(String text, String regex) {
        return text != null && matcher(text, regex).matches();
    }

    public static Optional<String> find(String text, String regex) {
        return group(text, regex, 0);
    }

    public static List<String> findAll(String text, String regex) {
        if (text == null) {
            return List.of();
        }
        return matcher(text, regex).results().map(MatchResult::group).toList();
    }

    public static Optional<String> group(String text, String regex, int index) {
        return firstMatch(text, regex).map(matcher -> matcher.group(index));
    }

    public static Optional<String> group(String text, String regex, String name) {
        return firstMatch(text, regex).map(matcher -> matcher.group(name));
    }

    public static List<String> groups(String text, String regex) {
        return firstMatch(text, regex)
                .map(matcher -> {
                    var result = new ArrayList<String>();
                    for (int i = 1; i <= matcher.groupCount(); i++) {
                        result.add(matcher.group(i));
                    }
                    return Collections.unmodifiableList(result);
                })
                .orElseGet(List::of);
    }

    public static Map<String, String> namedGroups(String text, String regex) {
        return firstMatch(text, regex)
                .map(matcher -> {
                    var result = new LinkedHashMap<String, String>();
                    matcher.pattern().namedGroups().entrySet().stream()
                            .sorted(Map.Entry.comparingByValue())
                            .forEach(entry -> result.put(entry.getKey(), matcher.group(entry.getValue())));
                    return Collections.unmodifiableMap(result);
                })
                .orElseGet(Map::of);
    }

    public static String replaceAll(String text, String regex, Function<MatchResult, String> replacer) {
        Objects.requireNonNull(text, "text must not be null");
        Objects.requireNonNull(replacer, "replacer must not be null");
        // The replacer result is inserted literally, so '$' and '\' need no escaping by the caller
        return matcher(text, regex).replaceAll(match -> Matcher.quoteReplacement(replacer.apply(match)));
    }

    public static List<String> split(String text, String regex) {
        if (text == null) {
            return List.of();
        }
        return pattern(regex)
                .splitAsStream(text)
                .filter(part -> !part.isEmpty())
                .toList();
    }

    public static String quote(String literal) {
        Objects.requireNonNull(literal, "literal must not be null");
        return Pattern.quote(literal);
    }

    private static Matcher matcher(String text, String regex) {
        return pattern(regex).matcher(text);
    }

    private static Optional<Matcher> firstMatch(String text, String regex) {
        if (text == null) {
            return Optional.empty();
        }
        var matcher = matcher(text, regex);
        return matcher.find() ? Optional.of(matcher) : Optional.empty();
    }
}
