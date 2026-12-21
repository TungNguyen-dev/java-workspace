package tungnn.tutor.java.tool.pricecompare.utils;

import java.util.regex.Pattern;

public final class TitleUtils {

    private static final Pattern MONEY = Pattern.compile("\\d{1,3}(?:[.,]\\d{3})+\\s?(?:₫|đ|VND|vnd)(?![\\p{L}\\d])");
    private static final Pattern NOISE = Pattern.compile(
            "(?iu)\\s(?:đã bán|trả góp|giao (?:thứ|nhanh|hàng|chủ nhật)|hết hàng|sắp về hàng|giá liên hệ|phân"
                    + " loại).*$");
    private static final int LEADING_PRICE_LIMIT = 20;

    private TitleUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    // Listing cards put prices, stock flags and banners around the product name; only the name is matched.
    public static String productName(String raw) {
        if (raw == null) {
            return "";
        }
        var text = raw.strip().replaceAll("\\s+", " ");
        var money = MONEY.matcher(text);
        if (money.find()) {
            if (money.start() <= LEADING_PRICE_LIMIT) {
                text = text.substring(money.end()).strip();
                var next = MONEY.matcher(text);
                if (next.find()) {
                    text = text.substring(0, next.start());
                }
            } else {
                text = text.substring(0, money.start());
            }
        }
        text = NOISE.matcher(text).replaceFirst("").strip();
        return text.isEmpty() ? raw.strip() : text;
    }
}
