package tungnn.tutor.java.infra.cron;

import com.cronutils.model.Cron;
import com.cronutils.model.definition.CronDefinition;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class AwsCronUtils {

    private AwsCronUtils() {
        throw new UnsupportedOperationException("Cannot instantiate utility class");
    }

    public static CronDefinition definition() {
        return CronDialect.AWS.definition();
    }

    public static Cron parse(String expression) {
        return CronUtils.parse(expression, CronDialect.AWS);
    }

    public static boolean isValid(String expression) {
        return CronUtils.isValid(expression, CronDialect.AWS);
    }

    public static String describe(String expression, Locale locale) {
        return CronUtils.describe(expression, CronDialect.AWS, locale);
    }

    public static String describe(String expression) {
        return CronUtils.describe(expression, CronDialect.AWS);
    }

    public static Optional<ZonedDateTime> nextExecution(String expression, ZonedDateTime referenceTime) {
        return CronUtils.nextExecution(expression, CronDialect.AWS, referenceTime);
    }

    public static Optional<ZonedDateTime> lastExecution(String expression, ZonedDateTime referenceTime) {
        return CronUtils.lastExecution(expression, CronDialect.AWS, referenceTime);
    }

    public static Optional<Duration> timeUntilNextExecution(String expression, ZonedDateTime referenceTime) {
        return CronUtils.timeUntilNextExecution(expression, CronDialect.AWS, referenceTime);
    }

    public static Optional<Duration> timeSinceLastExecution(String expression, ZonedDateTime referenceTime) {
        return CronUtils.timeSinceLastExecution(expression, CronDialect.AWS, referenceTime);
    }

    public static List<ZonedDateTime> nextExecutions(String expression, ZonedDateTime referenceTime, int count) {
        return CronUtils.nextExecutions(expression, CronDialect.AWS, referenceTime, count);
    }

    public static String restrictToDateRange(String expression, LocalDate dateFrom, LocalDate dateEnd) {
        return CronUtils.restrictToDateRange(expression, CronDialect.AWS, dateFrom, dateEnd);
    }

    public static String restrictToDaysOfMonth(String expression, Set<Integer> days, YearMonth yearMonth) {
        return CronUtils.restrictToDaysOfMonth(expression, CronDialect.AWS, days, yearMonth);
    }

    public static String wrapInCronFunction(String expression) {
        parse(expression);
        return "cron(" + String.join(" ", AwsDialectUtils.splitUnwrappedFields(expression)) + ")";
    }

    public static String toQuartz(String expression) {
        return CronUtils.convert(expression, CronDialect.AWS, CronDialect.QUARTZ);
    }

    public static String fromQuartz(String quartzExpression) {
        return CronUtils.convert(quartzExpression, CronDialect.QUARTZ, CronDialect.AWS);
    }

    public static String toUnix(String expression) {
        return CronUtils.convert(expression, CronDialect.AWS, CronDialect.UNIX);
    }

    public static String fromUnix(String unixExpression) {
        return CronUtils.convert(unixExpression, CronDialect.UNIX, CronDialect.AWS);
    }
}
