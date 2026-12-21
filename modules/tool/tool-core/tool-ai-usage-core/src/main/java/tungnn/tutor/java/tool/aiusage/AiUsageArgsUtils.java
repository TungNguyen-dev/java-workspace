package tungnn.tutor.java.tool.aiusage;

import java.time.Clock;
import java.util.Locale;
import java.util.Set;
import tungnn.tutor.java.ai.usage.UsageService;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.spi.UsageProvider;

public final class AiUsageArgsUtils {

    public static final String ALL = "all";
    public static final int DEFAULT_DAYS = 7;

    private AiUsageArgsUtils() {
        throw new UnsupportedOperationException("cannot instantiate utility class");
    }

    public static Set<String> providers(Object value, UsageService service) {
        var text = value == null ? ALL : value.toString().strip().toLowerCase(Locale.ROOT);
        if (text.isEmpty() || text.equals(ALL)) {
            return Set.of();
        }
        if (!service.providerIds().contains(text)) {
            throw new IllegalArgumentException(
                    "Unknown provider '" + text + "'. Available: " + service.providerIds());
        }
        return Set.of(text);
    }

    public static UsageQuery query(Object value, Clock clock) {
        var days = DEFAULT_DAYS;
        if (value != null && !value.toString().isBlank()) {
            try {
                days = (int) Math.round(Double.parseDouble(value.toString().strip()));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Days must be a number: " + value, e);
            }
        }
        return UsageQuery.lastDays(days, clock);
    }

    public static String configHint(UsageService service) {
        var hint = new StringBuilder("Providers without credentials are reported as NOT_CONFIGURED.");
        for (UsageProvider provider : service.providers()) {
            hint.append('\n').append(provider.id()).append(": ").append(provider.configHint());
        }
        return hint.toString();
    }
}
