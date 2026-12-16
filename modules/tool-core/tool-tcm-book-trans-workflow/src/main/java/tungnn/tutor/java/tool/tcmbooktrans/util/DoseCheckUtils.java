package tungnn.tutor.java.tool.tcmbooktrans.util;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownBlock.Heading;
import tungnn.tutor.java.infra.document.adapter.markdown.model.MarkdownElement.MarkdownDocument;
import tungnn.tutor.java.tool.tcmbooktrans.core.quality.DoseMismatch;

public final class DoseCheckUtils {

    private static final int SECTION_LEVEL = 3;
    private static final String CN_NUMBER = "[零一二两三四五六七八九十百半]+";
    private static final String VI_WORD =
            "(?<!\\p{IsLatin})(?:một|mốt|hai|ba|bốn|tư|năm|lăm|sáu|bảy|bẩy|tám|chín|mười|mươi|trăm|nửa)(?!\\p{IsLatin})";
    private static final String VI_NUMBER = VI_WORD + "(?:\\s+" + VI_WORD + ")*";
    private static final String NUMBER = "(?:\\d+(?:[.,]\\d+)?|" + CN_NUMBER + "|" + VI_NUMBER + ")";
    private static final String RANGE = "(?:[~～\\-–—至]|đến)";
    // The Latin look-ahead keeps units from matching the start of a longer word, e.g. "g" in "gừng"
    private static final String UNIT =
            "(?:克|毫升|升|钱|两|分|枚|片|个|条|粒|丸|只|斤|把|[gG]ram|[gG]am|mg|[mM][lL]|g|chỉ|lạng|cân|tiền|phân|quả|trái|lát|miếng|viên|con|lít|thăng|nắm|hạt|cái|chiếc|củ|nhánh)(?!\\p{IsLatin})";
    private static final Pattern DOSE = Pattern.compile(
            "(" + NUMBER + ")(?:\\s*" + RANGE + "\\s*(" + NUMBER + "))?\\s*" + UNIT + "(半|\\s+rưỡi(?!\\p{IsLatin}))?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final String DIGITS = "零一二三四五六七八九";
    private static final Map<String, Integer> VI_DIGITS = Map.ofEntries(
            Map.entry("một", 1),
            Map.entry("mốt", 1),
            Map.entry("hai", 2),
            Map.entry("ba", 3),
            Map.entry("bốn", 4),
            Map.entry("tư", 4),
            Map.entry("năm", 5),
            Map.entry("lăm", 5),
            Map.entry("sáu", 6),
            Map.entry("bảy", 7),
            Map.entry("bẩy", 7),
            Map.entry("tám", 8),
            Map.entry("chín", 9));

    private DoseCheckUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static Result compare(MarkdownDocument source, MarkdownDocument translated) {
        var sourceSections = split(source);
        var translatedSections = split(translated);
        var mismatches = new ArrayList<DoseMismatch>();
        if (sourceSections.size() != translatedSections.size()) {
            compareSection("document", whole(source), whole(translated), mismatches);
            return new Result(1, mismatches);
        }
        for (int i = 0; i < sourceSections.size(); i++) {
            var s = sourceSections.get(i);
            compareSection(s.title(), s.text(), translatedSections.get(i).text(), mismatches);
        }
        return new Result(sourceSections.size(), mismatches);
    }

    public static List<String> doses(String text) {
        var result = new ArrayList<String>();
        var matcher = DOSE.matcher(Normalizer.normalize(text, Normalizer.Form.NFC));
        while (matcher.find()) {
            if (matcher.group(3) != null && matcher.group(2) == null) {
                addHalfAbove(matcher.group(1), result);
            } else {
                addNumber(matcher.group(1), result);
            }
            addNumber(matcher.group(2), result);
        }
        result.sort(String::compareTo);
        return result;
    }

    public static String render(Result result) {
        var sb = new StringBuilder();
        sb.append("Sections compared: ").append(result.sections()).append("\n\n");
        if (result.mismatches().isEmpty()) {
            return sb.append("No mismatch.\n").toString();
        }
        sb.append("| Section | In the source only | In the translation only |\n| --- | --- | --- |\n");
        for (var m : result.mismatches()) {
            sb.append("| %s | %s | %s |%n"
                    .formatted(
                            m.section().replace("|", "\\|"),
                            String.join(", ", m.missing()),
                            String.join(", ", m.extra())));
        }
        return sb.toString();
    }

    private static String whole(MarkdownDocument doc) {
        return doc.toMarkdown();
    }

    private static List<Section> split(MarkdownDocument doc) {
        var sections = new ArrayList<Section>();
        var title = "preamble";
        var text = new StringBuilder();
        for (var block : doc.blocks()) {
            if (block instanceof Heading(int level, String text1) && level == SECTION_LEVEL) {
                sections.add(new Section(title, text.toString()));
                title = text1;
                text = new StringBuilder();
            } else {
                text.append(block.toMarkdown()).append('\n');
            }
        }
        sections.add(new Section(title, text.toString()));
        return sections;
    }

    private static void compareSection(String title, String source, String translated, List<DoseMismatch> out) {
        // a shared dose such as "each 30 g" is repeated per herb once the layout is rebuilt, so counts are not
        // comparable
        var expected = doses(source).stream().distinct().toList();
        var actual = doses(translated).stream().distinct().toList();
        var missing = new ArrayList<>(expected);
        var extra = new ArrayList<>(actual);
        for (var value : actual) {
            missing.remove(value);
        }
        for (var value : expected) {
            extra.remove(value);
        }
        if (!missing.isEmpty() || !extra.isEmpty()) {
            out.add(new DoseMismatch(title, missing, extra));
        }
    }

    private static void addNumber(String raw, List<String> out) {
        if (raw == null) {
            return;
        }
        var value = parse(raw);
        if (value != null) {
            out.add(value.stripTrailingZeros().toPlainString());
        }
    }

    private static void addHalfAbove(String raw, List<String> out) {
        var value = parse(raw);
        if (value != null) {
            out.add(value.add(new BigDecimal("0.5")).stripTrailingZeros().toPlainString());
        }
    }

    private static BigDecimal parse(String raw) {
        if (raw.chars().allMatch(c -> Character.isDigit(c) || c == '.' || c == ',')) {
            return new BigDecimal(raw.replace(',', '.'));
        }
        if (raw.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)) {
            return parseChinese(raw);
        }
        return parseVietnamese(raw);
    }

    private static BigDecimal parseVietnamese(String raw) {
        var words = raw.toLowerCase(Locale.ROOT).split("\\s+");
        if (words.length == 1 && words[0].equals("nửa")) {
            return new BigDecimal("0.5");
        }
        int total = 0;
        int current = 0;
        boolean pendingDigit = false;
        for (var word : words) {
            var digit = VI_DIGITS.get(word);
            if (digit != null) {
                if (pendingDigit) {
                    return null;
                }
                current += digit;
                pendingDigit = true;
            } else if (word.equals("mười")) {
                current += 10;
                pendingDigit = false;
            } else if (word.equals("mươi")) {
                current = (current == 0 ? 1 : current) * 10;
                pendingDigit = false;
            } else if (word.equals("trăm")) {
                total += (current == 0 ? 1 : current) * 100;
                current = 0;
                pendingDigit = false;
            } else {
                return null;
            }
        }
        return BigDecimal.valueOf(total + current);
    }

    private static BigDecimal parseChinese(String raw) {
        if (raw.equals("半")) {
            return new BigDecimal("0.5");
        }
        int total = 0;
        int current = 0;
        boolean sawDigit = false;
        for (char c : raw.toCharArray()) {
            int digit = c == '两' ? 2 : DIGITS.indexOf(c);
            if (digit >= 0) {
                current = digit;
                sawDigit = true;
            } else if (c == '十' || c == '百') {
                total += (sawDigit ? current : 1) * (c == '十' ? 10 : 100);
                current = 0;
                sawDigit = false;
            } else {
                return null;
            }
        }
        return BigDecimal.valueOf(total + (sawDigit ? current : 0));
    }

    public record Result(int sections, List<DoseMismatch> mismatches) {

        public Result {
            mismatches = List.copyOf(mismatches);
        }
    }

    private record Section(String title, String text) {}
}
