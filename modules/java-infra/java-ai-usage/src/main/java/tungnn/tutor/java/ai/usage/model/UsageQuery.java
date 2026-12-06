package tungnn.tutor.java.ai.usage.model;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public record UsageQuery(Instant from, Instant to) {

    public static final int MAX_DAYS = 366;

    public UsageQuery {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("Query start must be before its end");
        }
    }

    public static UsageQuery lastDays(int days, Clock clock) {
        if (days < 1 || days > MAX_DAYS) {
            throw new IllegalArgumentException("Days must be between 1 and " + MAX_DAYS);
        }
        var to = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        return new UsageQuery(to.minus(days, ChronoUnit.DAYS), to);
    }
}
