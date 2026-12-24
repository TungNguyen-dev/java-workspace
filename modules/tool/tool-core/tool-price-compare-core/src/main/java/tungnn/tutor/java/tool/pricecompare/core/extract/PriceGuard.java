package tungnn.tutor.java.tool.pricecompare.core.extract;

import java.math.BigDecimal;
import java.util.Set;
import java.util.regex.Pattern;
import tungnn.tutor.java.tool.pricecompare.utils.AmountUtils;

public final class PriceGuard {

    private final Set<String> numbersInSource;
    private final String source;

    public PriceGuard(String sourceText) {
        this.source = sourceText == null ? "" : sourceText;
        this.numbersInSource = AmountUtils.numbersIn(source);
    }

    public boolean isPresent(BigDecimal amount) {
        return amount != null && numbersInSource.contains(AmountUtils.canonical(amount));
    }

    public boolean isPercentPresent(BigDecimal percent) {
        if (percent == null) {
            return false;
        }
        var pattern = "(?<![\\d.,])" + Pattern.quote(AmountUtils.canonical(percent)) + "\\s?%";
        return Pattern.compile(pattern).matcher(source).find();
    }

    public boolean containsText(String text) {
        return text != null && !text.isBlank() && source.contains(text);
    }
}
