package tungnn.tutor.java.infra.cron;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import com.cronutils.mapper.CronMapper;
import com.cronutils.model.CronType;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CronUtilsTest {

    private static final String BASE_QUARTZ_CRON = "0 0 12 * * ? *";
    private static final int TARGET_MONTH = 10;
    private static final int TARGET_YEAR = 2026;

    @Nested
    @DisplayName("Tests for parsing")
    class ParsingTests {

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {"QUARTZ; 0 0 12 * * ? *", "UNIX; 0 12 * * 1-5", "SPRING; 0 0 12 * * ?"})
        void shouldParseAndAcceptValidExpression(CronType cronType, String expression) {
            assertThat(CronUtils.parseAndValidate(expression, cronType).asString())
                    .isEqualTo(expression);
            assertThat(CronUtils.isValid(expression, cronType)).isTrue();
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
        void shouldRejectInvalidExpression(CronType cronType, String expression) {
            assertThat(CronUtils.isValid(expression, cronType)).isFalse();
            assertThatIllegalArgumentException().isThrownBy(() -> CronUtils.parseAndValidate(expression, cronType));
        }

        @Test
        void shouldRejectNullArguments() {
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.parseAndValidate(null, CronType.UNIX))
                    .withMessage("cronExpression must not be null");
            assertThatNullPointerException()
                    .isThrownBy(() -> CronUtils.parseAndValidate("0 12 * * *", (CronType) null))
                    .withMessage("cronType must not be null");
        }
    }

    @Nested
    @DisplayName("Tests for describe")
    class DescribeTests {

        @Test
        void shouldDescribeExpression_InGivenLocale() {
            assertThat(CronUtils.describe("0 12 * * *", CronType.UNIX, Locale.ENGLISH))
                    .isEqualTo("at 12:00");
        }

        @Test
        void shouldDescribeParsedCron_InGivenLocale() {
            assertThat(CronUtils.describe(CronUtils.parseAndValidate("0 0 12 * * ?", CronType.QUARTZ), Locale.ENGLISH))
                    .isEqualTo("at 12:00");
        }
    }

    @Nested
    @DisplayName("Tests for migrate")
    class MigrateTests {

        @Test
        void shouldMigrateQuartzToUnix() {
            assertThat(CronUtils.migrate("0 0 12 ? * MON-FRI", CronType.QUARTZ, CronMapper.fromQuartzToUnix()))
                    .isEqualTo("0 12 * * 1-5");
        }

        @Test
        void shouldRejectInvalidSourceExpression() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> CronUtils.migrate("invalid", CronType.QUARTZ, CronMapper.fromQuartzToUnix()));
        }
    }

    @Nested
    @DisplayName("Tests for execution times")
    class ExecutionTimeTests {

        private final ZonedDateTime reference = ZonedDateTime.of(2026, 10, 1, 13, 0, 0, 0, ZoneOffset.UTC);

        @ParameterizedTest
        @CsvSource(
                delimiter = ';',
                value = {"UNIX; 0 12 * * *", "QUARTZ; 0 0 12 * * ?"})
        void shouldComputeExecutionTimesAndDurations(CronType cronType, String expression) {
            assertThat(CronUtils.getNextExecution(expression, cronType, reference))
                    .contains(ZonedDateTime.of(2026, 10, 2, 12, 0, 0, 0, ZoneOffset.UTC));
            assertThat(CronUtils.getLastExecution(expression, cronType, reference))
                    .contains(ZonedDateTime.of(2026, 10, 1, 12, 0, 0, 0, ZoneOffset.UTC));
            assertThat(CronUtils.getTimeToNextExecution(expression, cronType, reference))
                    .contains(Duration.ofHours(23));
            assertThat(CronUtils.getTimeFromLastExecution(expression, cronType, reference))
                    .contains(Duration.ofHours(1));
        }
    }

    @Nested
    @DisplayName("Tests for generateCronForDateRanges")
    class GenerateCronForDateRangesTests {

        @Nested
        @DisplayName("Happy Path Cases")
        class SuccessCases {

            @Test
            @DisplayName("Should generate valid cron when dateFrom equals dateEnd")
            void shouldGenerateCron_WhenSingleDayGiven() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 15);
                LocalDate dateEnd = LocalDate.of(2026, 10, 15);

                String result =
                        CronUtils.generateCronForDateRanges(BASE_QUARTZ_CRON, CronType.QUARTZ, dateFrom, dateEnd);

                assertThat(result).isEqualTo("0 0 12 15 10 ? 2026");
            }

            @Test
            @DisplayName("Should keep day of week for UNIX cron")
            void shouldKeepDayOfWeek_WhenUnixCronGiven() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 1);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                String result = CronUtils.generateCronForDateRanges("0 12 * * 1-5", CronType.UNIX, dateFrom, dateEnd);

                assertThat(result).isEqualTo("0 12 1-5 10 1-5");
            }

            @Test
            @DisplayName("Should generate valid range cron when dateFrom is before dateEnd")
            void shouldGenerateCron_WhenDateRangeGiven() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 1);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                String result =
                        CronUtils.generateCronForDateRanges(BASE_QUARTZ_CRON, CronType.QUARTZ, dateFrom, dateEnd);

                assertThat(result).isEqualTo("0 0 12 1-5 10 ? 2026");
            }
        }

        @Nested
        @DisplayName("Validation Failure Cases")
        class ExceptionCases {

            @Test
            @DisplayName("Should throw exception when dateFrom or dateEnd is null")
            void shouldThrowException_WhenDatesAreNull() {
                LocalDate validDate = LocalDate.of(2026, 10, 1);

                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.generateCronForDateRanges(BASE_QUARTZ_CRON, CronType.QUARTZ, null, validDate))
                        .withMessage("dateFrom and dateEnd must not be null");

                assertThatIllegalArgumentException()
                        .isThrownBy(() ->
                                CronUtils.generateCronForDateRanges(BASE_QUARTZ_CRON, CronType.QUARTZ, validDate, null))
                        .withMessage("dateFrom and dateEnd must not be null");
            }

            @Test
            @DisplayName("Should throw exception when dateFrom is after dateEnd")
            void shouldThrowException_WhenDateFromIsAfterDateEnd() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 10);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDateRanges(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, dateFrom, dateEnd))
                        .withMessage("dateFrom must be before or equal to dateEnd");
            }

            @Test
            @DisplayName("Should throw exception when dateFrom and dateEnd are in different months")
            void shouldThrowException_WhenDatesAreInDifferentMonths() {
                LocalDate dateFrom = LocalDate.of(2026, 10, 25);
                LocalDate dateEnd = LocalDate.of(2026, 11, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDateRanges(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, dateFrom, dateEnd))
                        .withMessage("dateFrom and dateEnd must be in the same month");
            }

            @Test
            @DisplayName("Should throw exception when dateFrom and dateEnd are in different years")
            void shouldThrowException_WhenDatesAreInDifferentYears() {
                LocalDate dateFrom = LocalDate.of(2025, 10, 1);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDateRanges(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, dateFrom, dateEnd))
                        .withMessage("dateFrom and dateEnd must be in the same year");
            }

            @Test
            @DisplayName("Should throw exception when base cron expression is invalid")
            void shouldThrowException_WhenBaseCronIsInvalid() {
                String invalidBaseCron = "INVALID CRON STRING";
                LocalDate dateFrom = LocalDate.of(2026, 10, 1);
                LocalDate dateEnd = LocalDate.of(2026, 10, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDateRanges(
                                invalidBaseCron, CronType.QUARTZ, dateFrom, dateEnd));
            }
        }
    }

    @Nested
    @DisplayName("Tests for generateCronForDayOfMonths")
    class GenerateCronForDayOfMonthsTests {

        @Nested
        @DisplayName("Happy Path Cases")
        class SuccessCases {

            @Test
            @DisplayName("Should generate valid cron for a single day of month")
            void shouldGenerateCron_WhenSingleDayGiven() {
                Set<Integer> dayOfMonths = Set.of(15);

                String result = CronUtils.generateCronForDayOfMonths(
                        BASE_QUARTZ_CRON, CronType.QUARTZ, dayOfMonths, TARGET_MONTH, TARGET_YEAR);

                assertThat(result).isEqualTo("0 0 12 15 10 ? 2026");
            }

            @Test
            @DisplayName("Should generate valid sorted cron for multiple discrete days of month")
            void shouldGenerateCron_WhenMultipleDaysGiven() {
                Set<Integer> dayOfMonths = Set.of(20, 1, 10, 5);

                String result = CronUtils.generateCronForDayOfMonths(
                        BASE_QUARTZ_CRON, CronType.QUARTZ, dayOfMonths, TARGET_MONTH, TARGET_YEAR);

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
                        .isThrownBy(() -> CronUtils.generateCronForDayOfMonths(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, null, TARGET_MONTH, TARGET_YEAR))
                        .withMessage("dayOfMonths cannot be null or empty");

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDayOfMonths(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, Collections.emptySet(), TARGET_MONTH, TARGET_YEAR))
                        .withMessage("dayOfMonths cannot be null or empty");
            }

            @Test
            @DisplayName("Should throw exception when dayOfMonths contains values outside 1-31")
            void shouldThrowException_WhenDayOfMonthIsOutOfRange() {
                Set<Integer> invalidLowDays = Set.of(0, 5);
                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDayOfMonths(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, invalidLowDays, TARGET_MONTH, TARGET_YEAR))
                        .withMessage("dayOfMonths must contain values between 1 and 31");

                Set<Integer> invalidHighDays = Set.of(1, 32);
                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDayOfMonths(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, invalidHighDays, TARGET_MONTH, TARGET_YEAR))
                        .withMessage("dayOfMonths must contain values between 1 and 31");
            }

            @Test
            @DisplayName("Should throw exception when month is outside 1-12")
            void shouldThrowException_WhenMonthIsOutOfRange() {
                Set<Integer> validDays = Set.of(1, 5);

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDayOfMonths(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, validDays, 0, TARGET_YEAR))
                        .withMessage("month must be between 1 and 12");

                assertThatIllegalArgumentException()
                        .isThrownBy(() -> CronUtils.generateCronForDayOfMonths(
                                BASE_QUARTZ_CRON, CronType.QUARTZ, validDays, 13, TARGET_YEAR))
                        .withMessage("month must be between 1 and 12");
            }
        }
    }

    @Nested
    @DisplayName("Tests for the generic core")
    class GenericCoreTests {

        private final ZonedDateTime reference = ZonedDateTime.of(2026, 10, 1, 13, 0, 0, 0, ZoneOffset.UTC);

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
            assertThat(CronUtils.executionTimeOf(expression, dialect).nextExecution(reference))
                    .contains(expected);
            assertThat(CronUtils.<Optional<ZonedDateTime>>evaluate(
                            expression, dialect, time -> time.nextExecution(reference)))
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
            assertThat(CronDialect.values())
                    .filteredOn(CronDialect::replacesDayOfWeekWithQuestionMark)
                    .containsExactly(CronDialect.QUARTZ, CronDialect.SPRING, CronDialect.AWS);
        }

        @Test
        void shouldReturnEqualResults_WhenEvaluatedConcurrently() {
            List<ZonedDateTime> results = IntStream.range(0, 1_000)
                    .parallel()
                    .mapToObj(index -> CronUtils.evaluate(
                                    "0 12 * * ? *", CronDialect.AWS, time -> time.nextExecution(reference))
                            .orElseThrow())
                    .toList();

            assertThat(results).hasSize(1_000).containsOnly(ZonedDateTime.of(2026, 10, 2, 12, 0, 0, 0, ZoneOffset.UTC));
        }
    }
}
