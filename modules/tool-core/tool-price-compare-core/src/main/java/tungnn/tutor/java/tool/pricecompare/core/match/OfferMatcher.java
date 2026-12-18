package tungnn.tutor.java.tool.pricecompare.core.match;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import tungnn.tutor.java.tool.pricecompare.core.model.ProductQuery;

public final class OfferMatcher {

    public static final String CONFIRMED_REASON = "confirmed by the model";
    private static final String HARD_PREFIX = "hard:";

    public record Match(boolean accepted, double score, String reason) {

        public boolean hard() {
            return reason != null && reason.startsWith(HARD_PREFIX);
        }
    }

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");
    private static final Pattern STORAGE = Pattern.compile("\\b(\\d+) ?(gb|tb)\\b");
    private static final double AMBIGUOUS_BAND = 0.2;
    private static final List<String> BAD_PHRASES = List.of(
            "cu",
            "like new",
            "likenew",
            "refurbished",
            "second hand",
            "2nd",
            "op lung",
            "cuong luc",
            "bao da",
            "phu kien",
            "mo hinh");

    private final double threshold;
    private final MatchConfirmer confirmer;

    public OfferMatcher(double threshold, MatchConfirmer confirmer) {
        if (threshold <= 0 || threshold > 1) {
            throw new IllegalArgumentException("threshold must be in (0, 1]: " + threshold);
        }
        this.threshold = threshold;
        this.confirmer = confirmer;
    }

    public Match evaluate(ProductQuery query, String title) {
        var rules = evaluateRules(query, title);
        if (rules.accepted()
                || confirmer == null
                || rules.score() < threshold - AMBIGUOUS_BAND
                || rules.score() >= threshold) {
            return rules;
        }
        if (rules.hard()) {
            return rules;
        }
        return confirmer.confirm(query, title)
                ? new Match(true, rules.score(), CONFIRMED_REASON)
                : new Match(false, rules.score(), "rejected by the model");
    }

    public Match evaluateRules(ProductQuery query, String title) {
        var normalizedTitle = normalize(title);
        var queryText = normalize(query.searchText() + " " + String.join(" ", query.keywords()));
        for (var phrase : BAD_PHRASES) {
            if (containsPhrase(normalizedTitle, phrase) && !containsPhrase(queryText, phrase)) {
                return new Match(false, 0, HARD_PREFIX + " unwanted listing type '" + phrase + "'");
            }
        }
        for (var exclude : query.excludeKeywords()) {
            var phrase = normalize(exclude);
            if (!phrase.isEmpty() && containsPhrase(normalizedTitle, phrase) && !containsPhrase(queryText, phrase)) {
                return new Match(false, 0, HARD_PREFIX + " excluded keyword '" + exclude + "'");
            }
        }
        var wantedStorage = storage(queryText);
        var titleStorage = storage(normalizedTitle);
        if (!wantedStorage.isEmpty()
                && !titleStorage.isEmpty()
                && java.util.Collections.disjoint(wantedStorage, titleStorage)) {
            return new Match(false, 0, HARD_PREFIX + " variant " + wantedStorage + " not in title " + titleStorage);
        }
        var required = requiredTokens(queryText);
        if (required.isEmpty()) {
            return new Match(false, 0, HARD_PREFIX + " empty query");
        }
        var titleTokens = new HashSet<>(List.of(normalizedTitle.split(" ")));
        var hit = required.stream().filter(titleTokens::contains).count();
        var score = (double) hit / required.size();
        var accepted = score >= threshold;
        return new Match(
                accepted,
                score,
                accepted
                        ? "matched %d/%d tokens".formatted(hit, required.size())
                        : "only %d/%d tokens matched".formatted(hit, required.size()));
    }

    private static List<String> requiredTokens(String queryText) {
        var tokens = new ArrayList<String>();
        for (var token : queryText.split(" ")) {
            if (!token.isEmpty() && !tokens.contains(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private static Set<String> storage(String normalized) {
        var found = new HashSet<String>();
        var matcher = STORAGE.matcher(normalized);
        while (matcher.find()) {
            found.add(matcher.group(1) + matcher.group(2));
        }
        return found;
    }

    private static boolean containsPhrase(String normalized, String phrase) {
        return (" " + normalized + " ").contains(" " + phrase + " ");
    }

    private static final Pattern STORAGE_SPACED = Pattern.compile("(\\d+) (gb|tb)\\b");
    private static final Pattern GIGA_SHORT = Pattern.compile("\\b(16|32|64|128|256|512) ?g\\b");
    private static final Pattern TERA_SHORT = Pattern.compile("\\b([124]) ?t\\b");

    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        var lower = text.toLowerCase(Locale.ROOT).replace('đ', 'd');
        var stripped = DIACRITICS
                .matcher(Normalizer.normalize(lower, Normalizer.Form.NFD))
                .replaceAll("");
        var spaced = NON_ALNUM.matcher(stripped).replaceAll(" ").strip();
        // "256 GB" and "256GB" must be the same token on both sides
        var joined = STORAGE_SPACED.matcher(spaced).replaceAll("$1$2");
        // Only common sizes, so a network label such as "5G" is never read as storage
        var giga = GIGA_SHORT.matcher(joined).replaceAll("$1gb");
        return TERA_SHORT.matcher(giga).replaceAll("$1tb");
    }
}
