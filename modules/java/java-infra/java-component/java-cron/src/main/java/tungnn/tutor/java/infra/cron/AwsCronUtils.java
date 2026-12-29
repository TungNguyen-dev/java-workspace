package tungnn.tutor.java.infra.cron;

import com.cronutils.model.Cron;
import com.cronutils.model.definition.CronDefinition;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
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

    public static Cron parseAndValidate(String cronExpression) {
        return CronUtils.parse(cronExpression, CronDialect.AWS);
    }

    public static boolean isValid(String cronExpression) {
        try {
            parseAndValidate(cronExpression);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String describe(String cronExpression, Locale locale) {
        return CronUtils.describe(parseAndValidate(cronExpression), locale);
    }

    public static String describe(String cronExpression) {
        return describe(cronExpression, Locale.getDefault());
    }

    public static Optional<ZonedDateTime> getNextExecution(String cronExpression, ZonedDateTime fromTime) {
        return CronUtils.evaluate(cronExpression, CronDialect.AWS, time -> time.nextExecution(fromTime));
    }

    public static Optional<ZonedDateTime> getLastExecution(String cronExpression, ZonedDateTime fromTime) {
        return CronUtils.evaluate(cronExpression, CronDialect.AWS, time -> time.lastExecution(fromTime));
    }

    public static Optional<Duration> getTimeToNextExecution(String cronExpression, ZonedDateTime fromTime) {
        return CronUtils.evaluate(cronExpression, CronDialect.AWS, time -> time.timeToNextExecution(fromTime));
    }

    public static Optional<Duration> getTimeFromLastExecution(String cronExpression, ZonedDateTime fromTime) {
        return CronUtils.evaluate(cronExpression, CronDialect.AWS, time -> time.timeFromLastExecution(fromTime));
    }

    public static String generateCronForDateRanges(String cronExpression, LocalDate dateFrom, LocalDate dateEnd) {
        return CronUtils.generateCronForDateRanges(
                CronDialect.AWS.normalize(cronExpression), CronDialect.AWS, dateFrom, dateEnd);
    }

    public static String generateCronForDayOfMonths(
            String cronExpression, Set<Integer> dayOfMonths, int month, int year) {
        return CronUtils.generateCronForDayOfMonths(
                CronDialect.AWS.normalize(cronExpression), CronDialect.AWS, dayOfMonths, month, year);
    }

    public static String toAwsExpression(String cronExpression) {
        parseAndValidate(cronExpression);
        return "cron(" + String.join(" ", AwsDialectUtils.splitUnwrappedFields(cronExpression)) + ")";
    }

    public static String toQuartz(String cronExpression) {
        return CronUtils.convert(cronExpression, CronDialect.AWS, CronDialect.QUARTZ);
    }

    public static String fromQuartz(String quartzExpression) {
        return CronUtils.convert(quartzExpression, CronDialect.QUARTZ, CronDialect.AWS);
    }

    public static String toUnix(String cronExpression) {
        return CronUtils.convert(cronExpression, CronDialect.AWS, CronDialect.UNIX);
    }

    public static String fromUnix(String unixExpression) {
        return CronUtils.convert(unixExpression, CronDialect.UNIX, CronDialect.AWS);
    }
}
