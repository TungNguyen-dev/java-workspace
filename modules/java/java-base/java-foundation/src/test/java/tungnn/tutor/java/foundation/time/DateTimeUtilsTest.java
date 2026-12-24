package tungnn.tutor.java.foundation.time;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import org.junit.jupiter.api.Test;

class DateTimeUtilsTest {

    private final LocalDate date = LocalDate.of(2024, 2, 10);

    @Test
    void parsesAndFormats() {
        assertThat(DateTimeUtils.parseDate("10/02/2024", "dd/MM/yyyy")).isEqualTo(date);
        assertThat(DateTimeUtils.parseDateTime("2024-02-10 08:30", "yyyy-MM-dd HH:mm"))
                .isEqualTo(date.atTime(8, 30));
        assertThat(DateTimeUtils.format(date, "yyyyMMdd")).isEqualTo("20240210");
    }

    @Test
    void convertsBetweenTypes() {
        var zone = ZoneOffset.ofHours(7);
        var dateTime = LocalDateTime.of(1970, 1, 1, 7, 0);

        assertThat(DateTimeUtils.toEpochMillis(dateTime, zone)).isZero();
        assertThat(DateTimeUtils.fromEpochMillis(0, zone)).isEqualTo(dateTime);
        assertThat(DateTimeUtils.toLocalDateTime(DateTimeUtils.toInstant(dateTime, zone), ZoneOffset.UTC))
                .isEqualTo(dateTime.minusHours(7));
        assertThat(DateTimeUtils.fromDate(DateTimeUtils.toDate(dateTime, zone), zone))
                .isEqualTo(dateTime);
        assertThat(DateTimeUtils.fromDate(new java.sql.Date(0), zone)).isEqualTo(dateTime);
    }

    @Test
    void computesBoundariesAndRanges() {
        assertThat(DateTimeUtils.startOfDay(date)).isEqualTo(date.atStartOfDay());
        assertThat(DateTimeUtils.endOfDay(date)).isEqualTo(date.atTime(LocalTime.MAX));
        assertThat(DateTimeUtils.startOfMonth(date)).isEqualTo(LocalDate.of(2024, 2, 1));
        assertThat(DateTimeUtils.endOfMonth(date)).isEqualTo(LocalDate.of(2024, 2, 29));
        assertThat(DateTimeUtils.daysBetween(date, date.plusDays(3))).isEqualTo(3);
        assertThat(DateTimeUtils.isWeekend(date)).isTrue();
        assertThat(DateTimeUtils.datesBetween(date, date.plusDays(1))).containsExactly(date, date.plusDays(1));
        assertThatThrownBy(() -> DateTimeUtils.datesBetween(date, date.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(DateTimeUtils.isBetween(date, date, date)).isTrue();
    }

    @Test
    void parsingRejectsDatesThatDoNotExist() {
        assertThatThrownBy(() -> DateTimeUtils.parseDate("2023-02-31", "yyyy-MM-dd"))
                .isInstanceOf(DateTimeParseException.class);
        assertThatThrownBy(() -> DateTimeUtils.parseDateTime("2023-04-31 10:00", "uuuu-MM-dd HH:mm"))
                .isInstanceOf(DateTimeParseException.class);
        assertThat(DateTimeUtils.parseDate("2024-02-29", "yyyy-MM-dd")).isEqualTo(LocalDate.of(2024, 2, 29));
    }
}
