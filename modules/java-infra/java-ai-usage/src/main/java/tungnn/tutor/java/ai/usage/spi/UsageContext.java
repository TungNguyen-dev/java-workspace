package tungnn.tutor.java.ai.usage.spi;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.function.UnaryOperator;

public record UsageContext(UnaryOperator<String> lookup, Duration timeout, Clock clock) {

    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    public UsageContext {
        Objects.requireNonNull(lookup, "lookup");
        Objects.requireNonNull(timeout, "timeout");
        Objects.requireNonNull(clock, "clock");
    }

    public static UsageContext of(UnaryOperator<String> lookup) {
        return new UsageContext(lookup, DEFAULT_TIMEOUT, Clock.systemUTC());
    }

    public String value(String key) {
        if (key == null) {
            return null;
        }
        var value = lookup.apply(key);
        return value == null || value.isBlank() ? null : value.strip();
    }

    public String value(String key, String fallback) {
        var value = value(key);
        return value == null ? fallback : value;
    }
}
