package tungnn.tutor.java.infra.cron;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class CronUtilsTest {

    private static final String BASE_QUARTZ_CRON = "0 0 12 * * ? *";
    private static final YearMonth TARGET_YEAR_MONTH = YearMonth.of(2026, 10);

    @Nested
    @DisplayName("Tests for parsing")
    class ParsingTests {

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {"QUARTZ; 0 0 12 * * ? *", "UNIX; 0 12 * * 1-5", "SPRING; 0 0 12 * * ?"})
        void shouldParseAndAcceptValidExpression(CronDialect dialect, String expression) {
            assertThat(CronUtils.parse(expression, dialect).asString()).isEqualTo(expression);
            assertThat(CronUtils.isValid(expression, dialect)).isTrue();
        }

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {
                    "QUARTZ; 0 0 12 * * *",
                    "QUARTZ; 0 0 25 * * ?",
                    "UNIX;   60 12 * * *",
                    "UNIX;   0 12 * *",
                    "SPRING; 0 0 12 * *",
                    "SPRING; 0 0 24 * * ?"
                })
        void shouldRejectInvalidExpression(CronDialect dialect, String expression) {
            assertThat(CronUtils.isValid(expression, dialect)).isFalse();
            assertThatIllegalArgumentException().isThrownBy(() -> CronUtils.parse(expression, dialect));
        }

        @Test
        void shouldRejectNullArguments() {
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.parse(null, CronDialect.UNIX))
                    .withMessage("cronExpression must not be null");
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.parse("0 12 * * *", null))
                    .withMessage("dialect must not be null");
        }
    }

    @Nested
    @DisplayName("Tests for null input")
    class NullInputTests {

        @ParameterizedTest
        @EnumSource(CronDialect.class)
        void shouldTreatNullExpressionAsInvalid(CronDialect dialect) {
            assertThat(CronUtils.isValid(null, dialect)).isFalse();
        }

        @Test
        void shouldRejectNullReferenceTime() {
            List<ThrowingCallable> calls = List.of(
                    () -> CronUtils.nextExecution("0 12 * * *", CronDialect.UNIX, null),
                    () -> CronUtils.lastExecution("0 12 * * *", CronDialect.UNIX, null),
                    () -> CronUtils.timeUntilNextExecution("0 12 * * *", CronDialect.UNIX, null),
                    () -> CronUtils.timeSinceLastExecution("0 12 * * *", CronDialect.UNIX, null),
                    () -> CronUtils.nextExecutions("0 12 * * *", CronDialect.UNIX, null, 0),
                    () -> CronUtils.nextExecutions("0 12 * * *", CronDialect.UNIX, null, 1));

            assertThat(calls)
                    .allSatisfy(call -> assertThatNullPointerException()
                            .isThrownBy(call)
                            .withMessage("referenceTime must not be null"));
        }
    }

    @Nested
    @DisplayName("Tests for describe")
    class DescribeTests {

        @Test
        void shouldDescribeExpression_InGivenLocale() {
            assertThat(CronUtils.describe("0 12 * * *", CronDialect.UNIX, Locale.ENGLISH))
                    .isEqualTo("at 12:00");
        }

        @Test
        void shouldDescribeExpression_InDefaultLocale() {
            assertThat(CronUtils.describe("0 12 * * *", CronDialect.UNIX))
                    .isEqualTo(CronUtils.describe("0 12 * * *", CronDialect.UNIX, Locale.getDefault()));
        }

        @Test
        void shouldDescribeParsedCron_InGivenLocale() {
            assertThat(CronUtils.describe(CronUtils.parse("0 0 12 * * ?", CronDialect.QUARTZ), Locale.ENGLISH))
                    .isEqualTo("at 12:00");
        }
    }

    @Nested
    @DisplayName("Tests for convert")
    class ConvertTests {

        @Test
        void shouldConvertQuartzToUnix() {
            assertThat(CronUtils.convert("0 0 12 ? * MON-FRI", CronDialect.QUARTZ, CronDialect.UNIX))
                    .isEqualTo("0 12 * * 1-5");
        }

        @Test
        void shouldRejectInvalidSourceExpression() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> CronUtils.convert("invalid", CronDialect.QUARTZ, CronDialect.UNIX));
        }
    }

    @Nested
    @DisplayName("Tests for execution times")
    class ExecutionTimeTests {

        private final ZonedDateTime referenceTime = ZonedDateTime.of(2026, 10, 1, 13, 0, 0, 0, ZoneOffset.UTC);

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {"UNIX; 0 12 * * *", "QUARTZ; 0 0 12 * * ?"})
        void shouldComputeExecutionTimesAndDurations(CronDialect dialect, String expression) {
            assertThat(CronUtils.nextExecution(expression, dialect, referenceTime))
                    .contains(ZonedDateTime.of(2026, 10, 2, 12, 0, 0, 0, ZoneOffset.UTC));
            assertThat(CronUtils.lastExecution(expression, dialect, referenceTime))
                    .contains(ZonedDateTime.of(2026, 10, 1, 12, 0, 0, 0, ZoneOffset.UTC));
            assertThat(CronUtils.timeUntilNextExecution(expression, dialect, referenceTime))
                    .contains(Duration.ofHours(23));
            assertThat(CronUtils.timeSinceLastExecution(expression, dialect, referenceTime))
                    .contains(Duration.ofHours(1));
        }
    }

    @Nested
    @DisplayName("Tests for nextExecutions")
    class NextExecutionsTests {

        private final ZonedDateTime referenceTime = ZonedDateTime.of(2026, 10, 1, 13, 0, 0, 0, ZoneOffset.UTC);

        @Test
        void shouldReturnRequestedNumberOfExecutions_InAscendingOrder() {
            assertThat(CronUtils.nextExecutions("0 12 * * *", CronDialect.UNIX, referenceTime, 3))
                    .containsExactly(
                            ZonedDateTime.of(2026, 10, 2, 12, 0, 0, 0, ZoneOffset.UTC),
                            ZonedDateTime.of(2026, 10, 3, 12, 0, 0, 0, ZoneOffset.UTC),
                            ZonedDateTime.of(2026, 10, 4, 12, 0, 0, 0, ZoneOffset.UTC));
        }

        @Test
        void shouldReturnEmptyList_WhenCountIsZero() {
            assertThat(CronUtils.nextExecutions("0 12 * * *", CronDialect.UNIX, referenceTime, 0))
                    .isEmpty();
        }

        @Test
        void shouldReturnFewerResults_WhenScheduleEnds() {
            assertThat(CronUtils.nextExecutions("0 0 12 1 1 ? 2027-2028", CronDialect.QUARTZ, referenceTime, 5))
                    .containsExactly(
                            ZonedDateTime.of(2027, 1, 1, 12, 0, 0, 0, ZoneOffset.UTC),
                            ZonedDateTime.of(2028, 1, 1, 12, 0, 0, 0, ZoneOffset.UTC));
        }

        @Test
        void shouldReturnImmutableList() {
            List<ZonedDateTime> executions = CronUtils.nextExecutions("0 12 * * *", CronDialect.UNIX, referenceTime, 1);

            assertThatExceptionOfType(UnsupportedOperationException.class)
                    .isThrownBy(() -> executions.add(referenceTime));
        }

        @Test
        void shouldRejectNegativeCount() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> CronUtils.nextExecutions("0 12 * * *", CronDialect.UNIX, referenceTime, -1))
                    .withMessage("count must not be negative: -1");
        }

        @Test
        void shouldRejectInvalidExpression_WhenCountIsZero() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> CronUtils.nextExecutions("invalid", CronDialect.UNIX, referenceTime, 0));
        }
    }

    @Nested
    @DisplayName("Tests for restrictToDateRange")
    class RestrictToDateRangeTests {

        @Nested
        @DisplayName("Happy Path Cases")
        class SuccessCases {

            @Test
            @DisplayName("Should generate valid cron when dateFrom equals dateEnd")
            void shouldRestrict_WhenSingleDayGiven() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 15);
                LocalDate dateEnd = LocalDate.of(2026, 10, 15);

                String result = CronUtils.restrictToDateRange(BASE_QUARTZ_CRON, CronDialect.QUARTZ, dateFrom, dateEnd);

                assertThat(result).isEqualTo("0 0 12 15 10 ? 2026");
            }

            @Test
            void shouldPinYear_WhenBaseExpressionOmitsIt() {
                LocalDate date = LocalDate.of(2026, 10, 15);

                assertThat(CronUtils.restrictToDateRange("0 0 12 * * ?", CronDialect.QUARTZ, date, date))
                        .isEqualTo("0 0 12 15 10 ? 2026");
                assertThat(CronUtils.restrictToDaysOfMonth(
                                "0 0 12 ? * MON-FRI", CronDialect.QUARTZ, Set.of(15), TARGET_YEAR_MONTH))
                        .isEqualTo("0 0 12 15 10 ? 2026");
            }

            @Test
            void shouldAcceptLeapDay_InLeapYear() {
                assertThat(CronUtils.restrictToDaysOfMonth(
                                BASE_QUARTZ_CRON, CronDialect.QUARTZ, Set.of(29), YearMonth.of(2028, 2)))
                        .isEqualTo("0 0 12 29 2 ? 2028");
            }

            @Test
            @DisplayName("Should generate valid range cron when dateFrom is before dateEnd")
            void shouldRestrict_WhenDateRangeGiven() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 1);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                String result = CronUtils.restrictToDateRange(BASE_QUARTZ_CRON, CronDialect.QUARTZ, dateFrom, dateEnd);

                assertThat(result).isEqualTo("0 0 12 1-5 10 ? 2026");
            }
        }

        @Nested
        @DisplayName("Validation Failure Cases")
        class ExceptionCases {

            @ParameterizedTest
            @CsvSource(
                    delimiter = ';',
                    value = {
                        "UNIX;     0 12 * * 1-5",
                        "CRON4J;   0 12 * * 1-5",
                        "SPRING;   0 0 12 * * ?",
                        "SPRING53; 0 0 12 * * MON-FRI"
                    })
            void shouldRejectDialectWithoutYearField(CronDialect dialect, String expression) {
                LocalDate date = LocalDate.of(2026, 10, 15);
                String message = "Cannot pin a year: " + dialect + " cron has no year field";

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.restrictToDateRange(expression, dialect, date, date))
                        .withMessage(message);
                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.restrictToDaysOfMonth(expression, dialect, Set.of(15), TARGET_YEAR_MONTH))
                        .withMessage(message);
            }

            @Test
            @DisplayName("Should throw exception when dateFrom or dateEnd is null")
            void shouldThrowException_WhenDatesAreNull() {
                LocalDate validDate = LocalDate.of(2026, 10, 1);

                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.restrictToDateRange(BASE_QUARTZ_CRON, CronDialect.QUARTZ, null, validDate))
                        .withMessage("dateFrom and dateEnd must not be null");

                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.restrictToDateRange(BASE_QUARTZ_CRON, CronDialect.QUARTZ, validDate, null))
                        .withMessage("dateFrom and dateEnd must not be null");
            }

            @Test
            @DisplayName("Should throw exception when dateFrom is after dateEnd")
            void shouldThrowException_WhenDateFromIsAfterDateEnd() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 10);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.restrictToDateRange(BASE_QUARTZ_CRON, CronDialect.QUARTZ, dateFrom, dateEnd))
                        .withMessage("dateFrom must be before or equal to dateEnd");
            }

            @Test
            @DisplayName("Should throw exception when dateFrom and dateEnd are in different months")
            void shouldThrowException_WhenDatesAreInDifferentMonths() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 25);
                LocalDate dateEnd = LocalDate.of(2026, 11, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.restrictToDateRange(BASE_QUARTZ_CRON, CronDialect.QUARTZ, dateFrom, dateEnd))
                        .withMessage("dateFrom and dateEnd must be in the same month");
            }

            @Test
            @DisplayName("Should throw exception when dateFrom and dateEnd are in different years")
            void shouldThrowException_WhenDatesAreInDifferentYears() {
                LocalDate dateFrom = LocalDate.of(2025, 10, 1);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.restrictToDateRange(BASE_QUARTZ_CRON, CronDialect.QUARTZ, dateFrom, dateEnd))
                        .withMessage("dateFrom and dateEnd must be in the same year");
            }

            @Test
            @DisplayName("Should throw exception when base cron expression is invalid")
            void shouldThrowException_WhenBaseCronIsInvalid() {
                String invalidBaseCron = "INVALID CRON STRING";
                LocalDate dateFrom = LocalDate.of(2026, 10, 1);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.restrictToDateRange(invalidBaseCron, CronDialect.QUARTZ, dateFrom, dateEnd));
            }
        }
    }

    @Nested
    @DisplayName("Tests for restrictToDaysOfMonth")
    class RestrictToDaysOfMonthTests {

        @Nested
        @DisplayName("Happy Path Cases")
        class SuccessCases {

            @Test
            @DisplayName("Should generate valid cron for a single day of month")
            void shouldRestrict_WhenSingleDayGiven() {
                Set<Integer> dayOfMonths = Set.of(15);

                String result = CronUtils.restrictToDaysOfMonth(
                        BASE_QUARTZ_CRON, CronDialect.QUARTZ, dayOfMonths, TARGET_YEAR_MONTH);

                assertThat(result).isEqualTo("0 0 12 15 10 ? 2026");
            }

            @Test
            @DisplayName("Should generate valid sorted cron for multiple discrete days of month")
            void shouldRestrict_WhenMultipleDaysGiven() {
                Set<Integer> dayOfMonths = Set.of(20, 1, 10, 5);

                String result = CronUtils.restrictToDaysOfMonth(
                        BASE_QUARTZ_CRON, CronDialect.QUARTZ, dayOfMonths, TARGET_YEAR_MONTH);

                assertThat(result).isEqualTo("0 0 12 1,5,10,20 10 ? 2026");
            }
        }

        @Nested
        @DisplayName("Validation Failure Cases")
        class ExceptionCases {

            @Test
            @DisplayName("Should throw exception when dayOfMonths is null or empty")
            void shouldThrowException_WhenDayOfMonthsIsNullOrEmpty() {
                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.restrictToDaysOfMonth(
                                BASE_QUARTZ_CRON, CronDialect.QUARTZ, null, TARGET_YEAR_MONTH))
                        .withMessage("dayOfMonths cannot be null or empty");

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.restrictToDaysOfMonth(
                                BASE_QUARTZ_CRON, CronDialect.QUARTZ, Collections.emptySet(), TARGET_YEAR_MONTH))
                        .withMessage("dayOfMonths cannot be null or empty");
            }

            @Test
            @DisplayName("Should throw exception when dayOfMonths contains values outside 1-31")
            void shouldThrowException_WhenDayOfMonthIsOutOfRange() {
                Set<Integer> invalidLowDays = Set.of(0, 5);
                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.restrictToDaysOfMonth(
                                BASE_QUARTZ_CRON, CronDialect.QUARTZ, invalidLowDays, TARGET_YEAR_MONTH))
                        .withMessage("dayOfMonths must contain values between 1 and 31");

                Set<Integer> invalidHighDays = Set.of(1, 32);
                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.restrictToDaysOfMonth(
                                BASE_QUARTZ_CRON, CronDialect.QUARTZ, invalidHighDays, TARGET_YEAR_MONTH))
                        .withMessage("dayOfMonths must contain values between 1 and 31");
            }

            @ParameterizedTest
            @CsvSource({"2026-02, 31", "2027-02, 29", "2026-04, 31"})
            void shouldRejectDay_MissingFromYearMonth(YearMonth yearMonth, int day) {
                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.restrictToDaysOfMonth(
                                BASE_QUARTZ_CRON, CronDialect.QUARTZ, Set.of(1, day), yearMonth))
                        .withMessage("Days [" + day + "] do not exist in " + yearMonth);
            }

            @Test
            void shouldRejectNullDay() {
                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.restrictToDaysOfMonth(
                                BASE_QUARTZ_CRON, CronDialect.QUARTZ, Collections.singleton(null), TARGET_YEAR_MONTH))
                        .withMessage("daysOfMonth must not contain null");
            }

            @Test
            @DisplayName("Should throw exception when yearMonth is null")
            void shouldThrowException_WhenYearMonthIsNull() {
                assertThatNullPointerException()
                        .isThrownBy(() -> CronUtils.restrictToDaysOfMonth(
                                BASE_QUARTZ_CRON, CronDialect.QUARTZ, Set.of(1, 5), null))
                        .withMessage("yearMonth must not be null");
            }
        }
    }

    @Nested
    @DisplayName("Tests for the generic core")
    class GenericCoreTests {

        private final ZonedDateTime referenceTime = ZonedDateTime.of(2026, 10, 1, 13, 0, 0, 0, ZoneOffset.UTC);

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {
                    "UNIX;     0 12 * * *",
                    "CRON4J;   0 12 * * *",
                    "QUARTZ;   0 0 12 * * ?",
                    "SPRING;   0 0 12 * * ?",
                    "SPRING53; 0 0 12 * * *",
                    "AWS;      0 12 * * ? *"
                })
        void shouldParseAndEvaluateEveryDialect(CronDialect dialect, String expression) {
            ZonedDateTime expected = ZonedDateTime.of(2026, 10, 2, 12, 0, 0, 0, ZoneOffset.UTC);

            assertThat(CronUtils.parse(expression, dialect).asString()).isEqualTo(expression);
            assertThat(CronUtils.executionTimeOf(expression, dialect).nextExecution(referenceTime))
                    .contains(expected);
            assertThat(CronUtils.<Optional<ZonedDateTime>>evaluate(
                            expression, dialect, time -> time.nextExecution(referenceTime)))
                    .contains(expected);
        }

        @Test
        void shouldNormalizeAwsInput() {
            assertThat(CronUtils.parse("cron(0 20-2 * * ? *)", CronDialect.AWS).asString())
                    .isEqualTo("0 20-23,0-2 * * ? *");
        }

        @Test
        void shouldRejectNullArguments() {
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.parse(null, CronDialect.UNIX))
                    .withMessage("cronExpression must not be null");
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.executionTimeOf("0 12 * * *", null))
                    .withMessage("dialect must not be null");
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.evaluate("0 12 * * *", CronDialect.UNIX, null))
                    .withMessage("query must not be null");
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.convert("0 12 * * *", null, CronDialect.UNIX))
                    .withMessage("source must not be null");
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.convert("0 12 * * *", CronDialect.UNIX, null))
                    .withMessage("target must not be null");
        }

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {
                    "AWS;    QUARTZ; 0 18 ? * MON-FRI *;   0 0 18 ? * MON-FRI *",
                    "QUARTZ; AWS;    0 0 18 ? * MON-FRI *; 0 18 ? * MON-FRI *",
                    "AWS;    UNIX;   0 18 ? * MON-FRI *;   0 18 * * 1-5",
                    "UNIX;   AWS;    0 18 * * 1-5;         0 18 ? * 2-6 *",
                    "QUARTZ; UNIX;   0 0 12 ? * MON-FRI;   0 12 * * 1-5",
                    "UNIX;   QUARTZ; 0 12 * * 1-5;         0 0 12 ? * 2-6 *",
                    "QUARTZ; CRON4J; 0 0 12 ? * MON-FRI;   0 12 * * 1-5",
                    "CRON4J; QUARTZ; 0 12 * * 1-5;         0 0 12 ? * 2-6 *",
                    "QUARTZ; SPRING; 0 0 12 ? * MON-FRI;   0 0 12 ? * 1-5",
                    "SPRING; QUARTZ; 0 0 12 ? * 1-5;       0 0 12 ? * 2-6 *"
                })
        void shouldConvertSupportedPairs(CronDialect source, CronDialect target, String expression, String expected) {
            assertThat(CronUtils.convert(expression, source, target)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"UNIX, SPRING", "AWS, SPRING53", "SPRING53, QUARTZ", "CRON4J, UNIX", "SPRING, AWS"})
        void shouldRejectUnsupportedPairs(CronDialect source, CronDialect target) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> CronUtils.convert("0 12 * * *", source, target))
                    .withMessage("Unsupported cron conversion from " + source + " to " + target);
        }

        @Test
        void shouldValidateAndNormalize_WhenSourceEqualsTarget() {
            assertThat(CronUtils.convert("cron(0 12 * * ? *)", CronDialect.AWS, CronDialect.AWS))
                    .isEqualTo("0 12 * * ? *");
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> CronUtils.convert("invalid", CronDialect.UNIX, CronDialect.UNIX));
        }

        @Test
        void shouldExposeDialectCapabilities() {
            assertThat(CronDialect.values())
                    .filteredOn(CronDialect::supportsYear)
                    .containsExactly(CronDialect.QUARTZ, CronDialect.AWS);
        }

        @Test
        void shouldReturnEqualResults_WhenEvaluatedConcurrently() {
            List<ZonedDateTime> results = IntStream.range(0, 1_000)
                    .parallel()
                    .mapToObj(index -> CronUtils.evaluate(
                                    "0 12 * * ? *", CronDialect.AWS, time -> time.nextExecution(referenceTime))
                            .orElseThrow())
                    .toList();

            assertThat(results).hasSize(1_000).containsOnly(ZonedDateTime.of(2026, 10, 2, 12, 0, 0, 0, ZoneOffset.UTC));
        }
    }
}
