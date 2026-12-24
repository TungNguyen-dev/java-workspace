package tungnn.tutor.java.foundation.lang;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;

public final class NumberUtils {

    private NumberUtils() {}

    public static OptionalInt parseInt(String text) {
        if (text == null) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(Integer.parseInt(text.strip()));
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    public static OptionalLong parseLong(String text) {
        if (text == null) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Long.parseLong(text.strip()));
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }

    public static OptionalDouble parseDouble(String text) {
        return toBigDecimal(text)
                .map(number -> OptionalDouble.of(number.doubleValue()))
                .orElseGet(OptionalDouble::empty);
    }

    public static int toInt(String text, int defaultValue) {
        return parseInt(text).orElse(defaultValue);
    }

    public static long toLong(String text, long defaultValue) {
        return parseLong(text).orElse(defaultValue);
    }

    public static double toDouble(String text, double defaultValue) {
        return parseDouble(text).orElse(defaultValue);
    }

    public static Optional<BigDecimal> toBigDecimal(String text) {
        if (text == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new BigDecimal(text.strip()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    public static boolean isNumeric(String text) {
        return toBigDecimal(text).isPresent();
    }

    public static BigDecimal round(BigDecimal value, int scale, RoundingMode mode) {
        Objects.requireNonNull(value, "value must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        return value.setScale(scale, mode);
    }

    public static double round(double value, int scale, RoundingMode mode) {
        // valueOf uses the decimal representation, so 2.675 rounds as written rather than as its binary value
        return round(BigDecimal.valueOf(value), scale, mode).doubleValue();
    }

    public static int clamp(long value, int min, int max) {
        return Math.clamp(value, min, max);
    }

    public static long clamp(long value, long min, long max) {
        return Math.clamp(value, min, max);
    }

    public static double clamp(double value, double min, double max) {
        return Math.clamp(value, min, max);
    }

    public static <T extends Comparable<? super T>> boolean isBetween(T value, T min, T max) {
        return value.compareTo(min) >= 0 && value.compareTo(max) <= 0;
    }

    public static BigDecimal percentage(BigDecimal part, BigDecimal total, int scale) {
        Objects.requireNonNull(part, "part must not be null");
        Objects.requireNonNull(total, "total must not be null");
        if (total.signum() == 0) {
            throw new IllegalArgumentException("total must not be zero");
        }
        return part.multiply(BigDecimal.valueOf(100)).divide(total, scale, RoundingMode.HALF_UP);
    }
}
