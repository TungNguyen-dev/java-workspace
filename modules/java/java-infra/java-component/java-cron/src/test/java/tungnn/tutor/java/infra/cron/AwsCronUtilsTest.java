package tungnn.tutor.java.infra.cron;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cronutils.model.CronType;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AwsCronUtilsTest {

    private static final String BASE_CRON = "cron(0 12 * * ? *)";

    private static ZonedDateTime utc(int year, int month, int day, int hour, int minute) {
        return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneOffset.UTC);
    }

    @Nested
    @DisplayName("Tests for parsing")
    class ParsingTests {

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "0 10 * * ? *",
                    "15 12 * * ? *",
                    "0 18 ? * MON-FRI *",
                    "0 8 1 * ? *",
                    "0/15 * * * ? *",
                    "0/10 * ? * MON-FRI *",
                    "0/5 8-17 ? * MON-FRI *",
                    "0/30 20-2 ? * MON-FRI *",
                    "5,35 14 * * ? *",
                    "15 10 ? * 6L 2019-2022"
                })
        void shouldAcceptAwsExamples_InBothForms(String expression) {
            assertDoesNotThrow(() -> AwsCronUtils.parseAndValidate(expression));
            assertDoesNotThrow(() -> AwsCronUtils.parseAndValidate("cron(" + expression + ")"));
            assertEquals("cron(" + expression + ")", AwsCronUtils.toAwsExpression(expression));
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "0 10 * * * *",
                    "0 10 1 * MON *",
                    "0 10 ? * ? *",
                    "0 10 * * ?",
                    "0 0 10 * * ? *",
                    "60 10 * * ? *",
                    "0 24 * * ? *",
                    "0 10 32 * ? *",
                    "0 10 * 13 ? *",
                    "0 10 ? * 0 *",
                    "0 10 ? * 8 *",
                    "0 10 * * ? 1969",
                    "0 10 * * ? 2200",
                    "0 10 ? * 3#1,6#3 *",
                    "0 10 ? * 2,3#1 *",
                    "0 10 ? * 2#6 *",
                    "0 10 ? * 2# *",
                    "0 20-2/2 * * ? *",
                    "0 25-2 * * ? *",
                    "0 10 ? NOV-FEB 2 *",
                    "0 10 ? * FRI-MON *",
                    "0 10 28-2 * ? *",
                    "0 10 * * ? 2030-2020",
                    "1|2 10 * * ? *",
                    ", 10 * * ? *",
                    "rate(5 minutes)",
                    "@daily",
                    "cron()",
                    ""
                })
        void shouldRejectInvalidExpression(String expression) {
            assertFalse(AwsCronUtils.isValid(expression));
            assertThrows(IllegalArgumentException.class, () -> AwsCronUtils.parseAndValidate(expression));
        }

        @Test
        void shouldDescribeExpression() {
            assertTrue(AwsCronUtils.describe(BASE_CRON, Locale.ENGLISH).contains("12:00"));
        }
    }

    @Nested
    @DisplayName("Tests for execution times")
    class ExecutionTimeTests {

        @ParameterizedTest
        @CsvSource({
            // 2026-10-01 is a Thursday
            "0 10 ? * 1 *,           2026-10-01T00:00Z, 2026-10-04T10:00Z",
            "0 10 ? * SUN *,         2026-10-01T00:00Z, 2026-10-04T10:00Z",
            "0 10 ? * L *,           2026-10-01T00:00Z, 2026-10-03T10:00Z",
            "0 10 ? * L *,           2026-10-03T11:00Z, 2026-10-10T10:00Z",
            "0 10 ? * 6L *,          2026-10-01T00:00Z, 2026-10-30T10:00Z",
            "0 10 ? * 2#1 *,         2026-10-01T00:00Z, 2026-10-05T10:00Z",
            "0 10 L * ? *,           2026-10-01T00:00Z, 2026-10-31T10:00Z",
            "0 10 LW * ? *,          2026-10-01T00:00Z, 2026-10-30T10:00Z",
            "0 10 15W * ? *,         2026-08-01T00:00Z, 2026-08-14T10:00Z",
            "0 22-2 * * ? *,         2026-10-01T02:30Z, 2026-10-01T22:00Z",
            "0 22-2 * * ? *,         2026-10-01T23:30Z, 2026-10-02T00:00Z",
            "0/30 20-2 ? * MON-FRI *, 2026-10-02T23:45Z, 2026-10-05T00:00Z",
            "50-10 10 * * ? *,       2026-10-01T10:10Z, 2026-10-01T10:50Z"
        })
        void shouldComputeNextExecution(String expression, ZonedDateTime from, ZonedDateTime expected) {
            assertEquals(
                    expected, AwsCronUtils.getNextExecution(expression, from).orElseThrow());
        }

        @Test
        void shouldComputeLastExecutionAndDurations() {
            ZonedDateTime from = utc(2026, 10, 1, 13, 0);

            assertEquals(
                    utc(2026, 10, 1, 12, 0),
                    AwsCronUtils.getLastExecution(BASE_CRON, from).orElseThrow());
            assertEquals(
                    Duration.ofHours(23),
                    AwsCronUtils.getTimeToNextExecution(BASE_CRON, from).orElseThrow());
            assertEquals(
                    Duration.ofHours(1),
                    AwsCronUtils.getTimeFromLastExecution(BASE_CRON, from).orElseThrow());
        }

        @Test
        void shouldReturnEmpty_WhenYearIsPast() {
            assertTrue(AwsCronUtils.getNextExecution("0 10 * * ? 2019", utc(2026, 1, 1, 0, 0))
                    .isEmpty());
        }
    }

    @Nested
    @DisplayName("Tests for generation")
    class GenerationTests {

        @Test
        void shouldGenerateCronForDateRange() {
            String result = AwsCronUtils.generateCronForDateRanges(
                    "cron(0 12 ? * MON-FRI *)", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5));

            assertEquals("0 12 1-5 10 ? 2026", result);
        }

        @Test
        void shouldGenerateCronForDayOfMonths() {
            assertEquals(
                    "0 12 1,15 10 ? 2026", AwsCronUtils.generateCronForDayOfMonths(BASE_CRON, Set.of(15, 1), 10, 2026));
        }

        @Test
        void shouldRejectInvalidInput() {
            LocalDate from = LocalDate.of(2026, 10, 5);
            LocalDate end = LocalDate.of(2026, 10, 1);

            assertThrows(
                    IllegalArgumentException.class, () -> AwsCronUtils.generateCronForDateRanges(BASE_CRON, from, end));
            assertThrows(
                    IllegalArgumentException.class,
                    () -> AwsCronUtils.generateCronForDayOfMonths(BASE_CRON, Set.of(1), 10, 2200));
        }
    }

    @Nested
    @DisplayName("Tests for dialect mapping")
    class MappingTests {

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {
                    "0 18 ? * MON-FRI *;  0 0 18 ? * MON-FRI *",
                    "0 10 ? * 2#1 *;      0 0 10 ? * 2#1 *",
                    "15 10 ? * 6L 2022;   0 15 10 ? * 6L 2022",
                    "0 10 LW * ? *;       0 0 10 LW * ? *"
                })
        void shouldMapToAndFromQuartz(String aws, String quartz) {
            assertEquals(quartz, AwsCronUtils.toQuartz(aws));
            assertEquals(aws, AwsCronUtils.fromQuartz(quartz));
        }

        @Test
        void shouldAddYear_WhenQuartzHasNone() {
            assertEquals("0 12 * * ? *", AwsCronUtils.fromQuartz("0 0 12 * * ?"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"30 0 12 * * ?", "* 0 12 * * ?", "0 0 12 ? * FRI-MON", "invalid"})
        void shouldRejectUnmappableQuartz(String quartz) {
            assertThrows(IllegalArgumentException.class, () -> AwsCronUtils.fromQuartz(quartz));
        }

        @Test
        void shouldRejectYearBeyondQuartzRange() {
            assertThrows(IllegalArgumentException.class, () -> AwsCronUtils.toQuartz("0 10 * * ? 2150"));
        }

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {
                    "0 18 ? * MON-FRI *; 0 18 * * 1-5",
                    "0 8 1 * ? *;        0 8 1 * *",
                    "0 8 ? * SUN *;      0 8 * * 0",
                    "0 8 ? * 1,7 *;      0 8 * * 0,6",
                    "15 12 * * ? *;      15 12 * * *"
                })
        void shouldMapToAndFromUnix(String aws, String unix) {
            assertEquals(unix, AwsCronUtils.toUnix(aws));
            assertEquals(unix, AwsCronUtils.toUnix(AwsCronUtils.fromUnix(unix)));
        }

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {
                    "0 18 * * 1-5; 0 18 ? * 2-6 *",
                    "0 8 1 * *;    0 8 1 * ? *",
                    "0 8 * * 7;    0 8 ? * 1 *",
                    "0 8 * * */2;  0 8 ? * */2 *",
                    "0 8 * * *;    0 8 * * ? *"
                })
        void shouldMapFromUnix(String unix, String aws) {
            assertEquals(aws, AwsCronUtils.fromUnix(unix));
        }

        @ParameterizedTest
        @ValueSource(strings = {"1/2", "2/2", "3/2", "7/2", "*/2", "2-6/2", "1,7", "MON-FRI"})
        void shouldKeepRunDays_WhenMappedToUnix(String dayOfWeek) {
            String aws = "0 10 ? * " + dayOfWeek + " *";
            String unix = AwsCronUtils.toUnix(aws);
            ZonedDateTime expected = utc(2026, 10, 1, 0, 0);
            ZonedDateTime actual = expected;

            for (int i = 0; i < 14; i++) {
                expected = AwsCronUtils.getNextExecution(aws, expected).orElseThrow();
                actual = CronUtils.getNextExecution(unix, CronType.UNIX, actual).orElseThrow();
                assertEquals(expected, actual, unix);
            }
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "0 10 * * ? 2026",
                    "0 10 L * ? *",
                    "0 10 15W * ? *",
                    "0 10 LW * ? *",
                    "0 10 ? * 6L *",
                    "0 10 ? * L *",
                    "0 10 ? * 2#1 *"
                })
        void shouldRejectUnmappableToUnix(String aws) {
            assertThrows(IllegalArgumentException.class, () -> AwsCronUtils.toUnix(aws));
        }

        @ParameterizedTest
        @ValueSource(strings = {"0 8 1 * 1", "0 8 * * 5-7", "0 8 * * 0-7", "0 8 * * 1/2", "0 0 8 * * *"})
        void shouldRejectUnmappableFromUnix(String unix) {
            assertThrows(IllegalArgumentException.class, () -> AwsCronUtils.fromUnix(unix));
        }
    }
}
