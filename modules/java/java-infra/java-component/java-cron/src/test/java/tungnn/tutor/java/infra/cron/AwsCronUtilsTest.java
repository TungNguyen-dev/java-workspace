package tungnn.tutor.java.infra.cron;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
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
            assertThatCode(() -> AwsCronUtils.parse(expression)).doesNotThrowAnyException();
            assertThatCode(() -> AwsCronUtils.parse("cron(" + expression + ")")).doesNotThrowAnyException();
            assertThat(AwsCronUtils.wrapInCronFunction(expression)).isEqualTo("cron(" + expression + ")");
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
            assertThat(AwsCronUtils.isValid(expression)).isFalse();
            assertThatIllegalArgumentException().isThrownBy(() -> AwsCronUtils.parse(expression));
        }

        @Test
        void shouldTreatNullExpressionAsInvalid() {
            assertThat(AwsCronUtils.isValid(null)).isFalse();
        }

        @Test
        void shouldDescribeExpression() {
            assertThat(AwsCronUtils.describe(BASE_CRON, Locale.ENGLISH)).contains("12:00");
        }
    }

    @Nested
    @DisplayName("Tests for execution times")
    class ExecutionTimeTests {

        @ParameterizedTest
        @CsvSource({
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
        void shouldComputeNextExecution(String expression, ZonedDateTime referenceTime, ZonedDateTime expected) {
            assertThat(AwsCronUtils.nextExecution(expression, referenceTime)).contains(expected);
        }

        @Test
        void shouldComputeLastExecutionAndDurations() {
            ZonedDateTime referenceTime = utc(2026, 10, 1, 13, 0);

            assertThat(AwsCronUtils.lastExecution(BASE_CRON, referenceTime)).contains(utc(2026, 10, 1, 12, 0));
            assertThat(AwsCronUtils.timeUntilNextExecution(BASE_CRON, referenceTime))
                    .contains(Duration.ofHours(23));
            assertThat(AwsCronUtils.timeSinceLastExecution(BASE_CRON, referenceTime))
                    .contains(Duration.ofHours(1));
        }

        @Test
        void shouldListUpcomingExecutions() {
            assertThat(AwsCronUtils.nextExecutions(BASE_CRON, utc(2026, 10, 1, 13, 0), 2))
                    .containsExactly(utc(2026, 10, 2, 12, 0), utc(2026, 10, 3, 12, 0));
        }

        @Test
        void shouldReturnEmpty_WhenYearIsPast() {
            assertThat(AwsCronUtils.nextExecution("0 10 * * ? 2019", utc(2026, 1, 1, 0, 0)))
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("Tests for date restriction")
    class DateRestrictionTests {

        @Test
        void shouldRestrictToDateRange() {
            String result = AwsCronUtils.restrictToDateRange(
                    "cron(0 12 ? * MON-FRI *)", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 5));

            assertThat(result).isEqualTo("0 12 1-5 10 ? 2026");
        }

        @Test
        void shouldRestrictToDaysOfMonth() {
            assertThat(AwsCronUtils.restrictToDaysOfMonth(BASE_CRON, Set.of(15, 1), YearMonth.of(2026, 10)))
                    .isEqualTo("0 12 1,15 10 ? 2026");
        }

        @Test
        void shouldRejectInvalidInput() {
            LocalDate dateFrom = LocalDate.of(2026, 10, 5);
            LocalDate dateEnd = LocalDate.of(2026, 10, 1);

            assertThatIllegalArgumentException()
                    .isThrownBy(() -> AwsCronUtils.restrictToDateRange(BASE_CRON, dateFrom, dateEnd));
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> AwsCronUtils.restrictToDaysOfMonth(BASE_CRON, Set.of(1), YearMonth.of(2200, 10)));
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
            assertThat(AwsCronUtils.toQuartz(aws)).isEqualTo(quartz);
            assertThat(AwsCronUtils.fromQuartz(quartz)).isEqualTo(aws);
        }

        @Test
        void shouldAddYear_WhenQuartzHasNone() {
            assertThat(AwsCronUtils.fromQuartz("0 0 12 * * ?")).isEqualTo("0 12 * * ? *");
        }

        @ParameterizedTest
        @ValueSource(strings = {"30 0 12 * * ?", "* 0 12 * * ?", "0 0 12 ? * FRI-MON", "invalid"})
        void shouldRejectUnmappableQuartz(String quartz) {
            assertThatIllegalArgumentException().isThrownBy(() -> AwsCronUtils.fromQuartz(quartz));
        }

        @Test
        void shouldRejectYearBeyondQuartzRange() {
            assertThatIllegalArgumentException().isThrownBy(() -> AwsCronUtils.toQuartz("0 10 * * ? 2150"));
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
            assertThat(AwsCronUtils.toUnix(aws)).isEqualTo(unix);
            assertThat(AwsCronUtils.toUnix(AwsCronUtils.fromUnix(unix))).isEqualTo(unix);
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
            assertThat(AwsCronUtils.fromUnix(unix)).isEqualTo(aws);
        }

        @ParameterizedTest
        @ValueSource(strings = {"1/2", "2/2", "3/2", "7/2", "*/2", "2-6/2", "1,7", "MON-FRI"})
        void shouldKeepRunDays_WhenMappedToUnix(String dayOfWeek) {
            String aws = "0 10 ? * " + dayOfWeek + " *";
            String unix = AwsCronUtils.toUnix(aws);
            ZonedDateTime expected = utc(2026, 10, 1, 0, 0);
            ZonedDateTime actual = expected;

            for (int i = 0; i < 14; i++) {
                expected = AwsCronUtils.nextExecution(aws, expected).orElseThrow();
                assertThat(CronUtils.nextExecution(unix, CronDialect.UNIX, actual))
                        .as(unix)
                        .contains(expected);
                actual = expected;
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
            assertThatIllegalArgumentException().isThrownBy(() -> AwsCronUtils.toUnix(aws));
        }

        @ParameterizedTest
        @ValueSource(strings = {"0 8 1 * 1", "0 8 * * 5-7", "0 8 * * 0-7", "0 8 * * 1/2", "0 0 8 * * *"})
        void shouldRejectUnmappableFromUnix(String unix) {
            assertThatIllegalArgumentException().isThrownBy(() -> AwsCronUtils.fromUnix(unix));
        }
    }
}
