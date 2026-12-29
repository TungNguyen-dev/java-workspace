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
import java.util.Locale;
import java.util.Set;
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
}
