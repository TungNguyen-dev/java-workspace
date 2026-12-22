package tungnn.tutor.java.tool.citationcheck.verify;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import tungnn.tutor.java.tool.citationcheck.model.ReferenceEntry;

public final class MetadataMatchUtils {

    private static final double TITLE_THRESHOLD = 0.8;
    private static final int MIN_CONTAINMENT_LENGTH = 15;
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]+");

    private MetadataMatchUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public record Match(boolean match, String reason) {}

    public static Match match(ReferenceEntry entry, SourceMetadata source) {
        var problems = new ArrayList<String>();
        if (entry.title() == null || entry.title().isBlank()) {
            problems.add("the reference has no title to compare");
        } else if (!titleMatches(entry.title(), source.title())) {
            problems.add("title differs (source: " + (source.title() == null ? "none" : source.title()) + ")");
        }
        if (entry.year() != null && source.year() != null && !entry.year().equals(source.year())) {
            problems.add("year differs (reference: " + entry.year() + ", source: " + source.year() + ")");
        }
        if (entry.authors() != null
                && !entry.authors().isBlank()
                && source.firstAuthor() != null
                && !source.firstAuthor().isBlank()
                && !normalize(entry.authors()).contains(normalize(familyName(source.firstAuthor())))) {
            problems.add("first author differs (source: " + source.firstAuthor() + ")");
        }
        return problems.isEmpty()
                ? new Match(true, "")
                : new Match(false, "Metadata mismatch: " + String.join("; ", problems));
    }

    public static boolean titleMatches(String reference, String source) {
        var left = normalize(reference);
        var right = normalize(source);
        if (left.isEmpty() || right.isEmpty()) {
            return false;
        }
        var shorter = left.length() <= right.length() ? left : right;
        var longer = shorter == left ? right : left;
        if (shorter.length() >= MIN_CONTAINMENT_LENGTH && longer.contains(shorter)) {
            return true;
        }
        return jaccard(tokens(left), tokens(right)) >= TITLE_THRESHOLD;
    }

    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        var decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        var plain =
                DIACRITICS.matcher(decomposed).replaceAll("").replace('đ', 'd').replace('Đ', 'd');
        return NON_ALPHANUMERIC
                .matcher(plain.toLowerCase(Locale.ROOT))
                .replaceAll(" ")
                .strip();
    }

    private static String familyName(String author) {
        var comma = author.indexOf(',');
        return comma > 0 ? author.substring(0, comma) : author;
    }

    private static Set<String> tokens(String normalized) {
        return new HashSet<>(Set.of(normalized.split(" ")));
    }

    private static double jaccard(Set<String> left, Set<String> right) {
        var intersection = new HashSet<>(left);
        intersection.retainAll(right);
        var union = new HashSet<>(left);
        union.addAll(right);
        return union.isEmpty() ? 0 : (double) intersection.size() / union.size();
    }
}
