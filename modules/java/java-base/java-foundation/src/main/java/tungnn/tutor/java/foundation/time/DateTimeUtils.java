package tungnn.tutor.java.foundation.time;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalAdjusters;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class DateTimeUtils {

    private static final Map<String, DateTimeFormatter> FORMATTERS = new ConcurrentHashMap<>();

    private static final Map<String, DateTimeFormatter> PARSERS = new ConcurrentHashMap<>();

    private DateTimeUtils() {}

    public static DateTimeFormatter formatter(String pattern) {
        Objects.requireNonNull(pattern, "pattern must not be null");
        return FORMATTERS.computeIfAbsent(pattern, DateTimeFormatter::ofPattern);
    }

    public static LocalDate parseDate(String text, String pattern) {
        Objects.requireNonNull(text, "text must not be null");
        return LocalDate.parse(text, parser(pattern));
    }

    public static LocalDateTime parseDateTime(String text, String pattern) {
        Objects.requireNonNull(text, "text must not be null");
        return LocalDateTime.parse(text, parser(pattern));
    }

    private static DateTimeFormatter parser(String pattern) {
        Objects.requireNonNull(pattern, "pattern must not be null");
        // STRICT rejects dates such as 31 February; the default era lets it accept "yyyy" as well as "uuuu"
        return PARSERS.computeIfAbsent(
                pattern,
                key -> new DateTimeFormatterBuilder()
                        .appendPattern(key)
                        .parseDefaulting(ChronoField.ERA, 1)
                        .toFormatter()
                        .withResolverStyle(ResolverStyle.STRICT));
    }

    public static String format(TemporalAccessor temporal, String pattern) {
        Objects.requireNonNull(temporal, "temporal must not be null");
        return formatter(pattern).format(temporal);
    }

    public static Instant toInstant(LocalDateTime dateTime, ZoneId zone) {
        Objects.requireNonNull(dateTime, "dateTime must not be null");
        Objects.requireNonNull(zone, "zone must not be null");
        return dateTime.atZone(zone).toInstant();
    }

    public static LocalDateTime toLocalDateTime(Instant instant, ZoneId zone) {
        Objects.requireNonNull(instant, "instant must not be null");
        Objects.requireNonNull(zone, "zone must not be null");
        return LocalDateTime.ofInstant(instant, zone);
    }

    public static LocalDateTime fromEpochMillis(long epochMillis, ZoneId zone) {
        return toLocalDateTime(Instant.ofEpochMilli(epochMillis), zone);
    }

    public static long toEpochMillis(LocalDateTime dateTime, ZoneId zone) {
        return toInstant(dateTime, zone).toEpochMilli();
    }

    public static Date toDate(LocalDateTime dateTime, ZoneId zone) {
        return Date.from(toInstant(dateTime, zone));
    }

    public static LocalDateTime fromDate(Date date, ZoneId zone) {
        Objects.requireNonNull(date, "date must not be null");
        // java.sql.Date does not support toInstant, getTime works for every subclass
        return fromEpochMillis(date.getTime(), zone);
    }

    public static LocalDateTime startOfDay(LocalDate date) {
        return date.atStartOfDay();
    }

    public static LocalDateTime endOfDay(LocalDate date) {
        return date.atTime(LocalTime.MAX);
    }

    public static LocalDate startOfMonth(LocalDate date) {
        return date.with(TemporalAdjusters.firstDayOfMonth());
    }

    public static LocalDate endOfMonth(LocalDate date) {
        return date.with(TemporalAdjusters.lastDayOfMonth());
    }

    public static long daysBetween(LocalDate start, LocalDate end) {
        return ChronoUnit.DAYS.between(start, end);
    }

    public static boolean isWeekend(LocalDate date) {
        var day = date.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    public static List<LocalDate> datesBetween(LocalDate start, LocalDate end) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("end must not be before start");
        }
        return start.datesUntil(end.plusDays(1)).toList();
    }

    public static <T extends Comparable<? super T>> boolean isBetween(T value, T start, T end) {
        return value.compareTo(start) >= 0 && value.compareTo(end) <= 0;
    }
}
