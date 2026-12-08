package tungnn.tutor.java.tool.aihistory.core.aggregate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

public record TimeWindow(Instant from, Instant to) {

    public TimeWindow {
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("The start of the time window must be before its end");
        }
    }

    public static TimeWindow of(String date, String since, String until, Clock clock) {
        var zone = clock.getZone();
        if (date != null && (since != null || until != null)) {
            throw new IllegalArgumentException("--date cannot be combined with --since or --until");
        }
        var today = LocalDate.now(clock);
        if (since == null && until == null) {
            var day = date == null ? today : parseDate(date);
            return new TimeWindow(
                    day.atStartOfDay(zone).toInstant(),
                    day.plusDays(1).atStartOfDay(zone).toInstant());
        }
        var from = since == null
                ? today.atStartOfDay(zone).toInstant()
                : parseDateTime(since, today).atZone(zone).toInstant();
        var to = until == null
                ? today.plusDays(1).atStartOfDay(zone).toInstant()
                : parseDateTime(until, today).atZone(zone).toInstant();
        return new TimeWindow(from, to);
    }

    public boolean contains(Instant instant) {
        return !instant.isBefore(from) && instant.isBefore(to);
    }

    private static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date, expected yyyy-MM-dd: " + text);
        }
    }

    private static LocalDateTime parseDateTime(String text, LocalDate today) {
        try {
            if (text.contains("T")) {
                return LocalDateTime.parse(text);
            }
            return text.contains(":")
                    ? today.atTime(LocalTime.parse(text))
                    : LocalDate.parse(text).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid time, expected HH:mm, yyyy-MM-dd or yyyy-MM-ddTHH:mm: " + text);
        }
    }
}
