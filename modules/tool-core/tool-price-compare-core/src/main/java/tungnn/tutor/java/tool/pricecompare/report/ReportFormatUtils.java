package tungnn.tutor.java.tool.pricecompare.report;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class ReportFormatUtils {

    private ReportFormatUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static String vnd(BigDecimal amount) {
        if (amount == null) {
            return "";
        }
        var format = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.GERMANY));
        return format.format(amount) + " ₫";
    }
}
