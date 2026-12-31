package tungnn.tutor.java.core.sample.foundation;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import tungnn.tutor.java.foundation.time.DateTimeUtils;

public class DateTimeUtilsSample {

    static void main(String[] args) {
        LocalDate date = DateTimeUtils.parseDate("14/02/2026", "dd/MM/yyyy");
        System.out.println("Formatted: " + DateTimeUtils.format(date, "yyyy-MM-dd"));
        try {
            DateTimeUtils.parseDate("31/02/2026", "dd/MM/yyyy");
        } catch (DateTimeParseException e) {
            System.out.println("Strict parsing: " + e.getMessage());
        }

        System.out.println("Month: " + DateTimeUtils.startOfMonth(date) + " to " + DateTimeUtils.endOfMonth(date));
        System.out.println("Weekend: " + DateTimeUtils.isWeekend(date));
        System.out.println("Days to March: " + DateTimeUtils.daysBetween(date, LocalDate.of(2026, 3, 1)));
        System.out.println("Range: " + DateTimeUtils.datesBetween(date, date.plusDays(2)));

        LocalDateTime meeting = date.atTime(9, 30);
        Instant instant = DateTimeUtils.toInstant(meeting, ZoneId.of("Asia/Ho_Chi_Minh"));
        System.out.println("Instant: " + instant);
        System.out.println("In Tokyo: " + DateTimeUtils.toLocalDateTime(instant, ZoneId.of("Asia/Tokyo")));
    }
}
