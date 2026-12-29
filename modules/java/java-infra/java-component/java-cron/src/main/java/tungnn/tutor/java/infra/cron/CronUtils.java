package tungnn.tutor.java.infra.cron;

import static com.cronutils.model.field.expression.FieldExpressionFactory.and;
import static com.cronutils.model.field.expression.FieldExpressionFactory.between;
import static com.cronutils.model.field.expression.FieldExpressionFactory.on;
import static com.cronutils.model.field.expression.FieldExpressionFactory.questionMark;

import com.cronutils.builder.CronBuilder;
import com.cronutils.descriptor.CronDescriptor;
import com.cronutils.mapper.CronMapper;
import com.cronutils.model.Cron;
import com.cronutils.model.CronType;
import com.cronutils.model.field.CronFieldName;
import com.cronutils.model.field.expression.FieldExpression;
import com.cronutils.model.time.ExecutionTime;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public final class CronUtils {

    private CronUtils() {
        throw new UnsupportedOperationException("Cannot instantiate utility class");
    }

    public static Cron parse(String expression, CronDialect dialect) {
        Objects.requireNonNull(expression, "cronExpression must not be null");
        Objects.requireNonNull(dialect, "dialect must not be null");
        return dialect.parse(expression);
    }

    public static ExecutionTime executionTimeOf(String expression, CronDialect dialect) {
        return ExecutionTime.forCron(parse(expression, dialect));
    }

    public static <T> T evaluate(String expression, CronDialect dialect, Function<ExecutionTime, T> query) {
        Objects.requireNonNull(query, "query must not be null");
        return query.apply(executionTimeOf(expression, dialect));
    }

    public static String convert(String expression, CronDialect source, CronDialect target) {
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(target, "target must not be null");
        if (source == target) {
            return parse(expression, source).asString();
        }
        return switch (source) {
            case AWS ->
                switch (target) {
                    case QUARTZ -> AwsDialectUtils.toQuartz(expression);
                    case UNIX -> AwsDialectUtils.toUnix(expression);
                    default -> throw unsupportedConversion(source, target);
                };
            case QUARTZ ->
                switch (target) {
                    case AWS -> AwsDialectUtils.fromQuartz(expression);
                    case UNIX -> mapWith(CronMapper.fromQuartzToUnix(), expression, source);
                    case CRON4J -> mapWith(CronMapper.fromQuartzToCron4j(), expression, source);
                    case SPRING -> mapWith(CronMapper.fromQuartzToSpring(), expression, source);
                    default -> throw unsupportedConversion(source, target);
                };
            case UNIX ->
                switch (target) {
                    case AWS -> AwsDialectUtils.fromUnix(expression);
                    case QUARTZ -> mapWith(CronMapper.fromUnixToQuartz(), expression, source);
                    default -> throw unsupportedConversion(source, target);
                };
            case CRON4J ->
                switch (target) {
                    case QUARTZ -> mapWith(CronMapper.fromCron4jToQuartz(), expression, source);
                    default -> throw unsupportedConversion(source, target);
                };
            case SPRING ->
                switch (target) {
                    case QUARTZ -> mapWith(CronMapper.fromSpringToQuartz(), expression, source);
                    default -> throw unsupportedConversion(source, target);
                };
            case SPRING53 -> throw unsupportedConversion(source, target);
        };
    }

    private static String mapWith(CronMapper mapper, String expression, CronDialect source) {
        return mapper.map(parse(expression, source)).asString();
    }

    private static IllegalArgumentException unsupportedConversion(CronDialect source, CronDialect target) {
        return new IllegalArgumentException("Unsupported cron conversion from " + source + " to " + target);
    }

    public static Cron parseAndValidate(String cronExpression, CronType cronType) {
        return parse(cronExpression, dialectFor(cronExpression, cronType));
    }

    public static boolean isValid(String cronExpression, CronType cronType) {
        try {
            parseAndValidate(cronExpression, cronType);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String describe(Cron cron, Locale locale) {
        Objects.requireNonNull(cron, "cron must not be null");
        Objects.requireNonNull(locale, "locale must not be null");
        return CronDescriptor.instance(locale).describe(cron);
    }

    public static String describe(String cronExpression, CronType cronType, Locale locale) {
        Cron cron = parseAndValidate(cronExpression, cronType);
        return describe(cron, locale);
    }

    public static String describe(String cronExpression, CronType cronType) {
        return describe(cronExpression, cronType, Locale.getDefault());
    }

    public static String migrate(String cronExpression, CronType sourceType, CronMapper mapper) {
        Objects.requireNonNull(mapper, "mapper must not be null");
        return mapWith(mapper, cronExpression, dialectFor(cronExpression, sourceType));
    }

    public static Optional<ZonedDateTime> getNextExecution(
            String cronExpression, CronType cronType, ZonedDateTime fromTime) {
        return evaluate(cronExpression, dialectFor(cronExpression, cronType), time -> time.nextExecution(fromTime));
    }

    public static Optional<ZonedDateTime> getLastExecution(
            String cronExpression, CronType cronType, ZonedDateTime fromTime) {
        return evaluate(cronExpression, dialectFor(cronExpression, cronType), time -> time.lastExecution(fromTime));
    }

    public static Optional<Duration> getTimeToNextExecution(
            String cronExpression, CronType cronType, ZonedDateTime fromTime) {
        return evaluate(
                cronExpression, dialectFor(cronExpression, cronType), time -> time.timeToNextExecution(fromTime));
    }

    public static Optional<Duration> getTimeFromLastExecution(
            String cronExpression, CronType cronType, ZonedDateTime fromTime) {
        return evaluate(
                cronExpression, dialectFor(cronExpression, cronType), time -> time.timeFromLastExecution(fromTime));
    }

    public static String generateCronForDateRanges(
            String cronExpression, CronType cronType, LocalDate dateFrom, LocalDate dateEnd) {

        validateDateRange(dateFrom, dateEnd);

        return generateCronForDateRanges(cronExpression, dialectFor(cronExpression, cronType), dateFrom, dateEnd);
    }

    static String generateCronForDateRanges(
            String cronExpression, CronDialect dialect, LocalDate dateFrom, LocalDate dateEnd) {

        validateDateRange(dateFrom, dateEnd);

        int startDay = dateFrom.getDayOfMonth();
        int endDay = dateEnd.getDayOfMonth();
        FieldExpression daysOfMonth = (startDay == endDay) ? on(startDay) : between(startDay, endDay);

        return restrictDates(cronExpression, dialect, daysOfMonth, YearMonth.from(dateFrom));
    }

    private static void validateDateRange(LocalDate dateFrom, LocalDate dateEnd) {
        if (dateFrom == null || dateEnd == null) {
            throw new IllegalArgumentException("dateFrom and dateEnd must not be null");
        }
        if (dateFrom.isAfter(dateEnd)) {
            throw new IllegalArgumentException("dateFrom must be before or equal to dateEnd");
        }
        if (dateFrom.getMonthValue() != dateEnd.getMonthValue()) {
            throw new IllegalArgumentException("dateFrom and dateEnd must be in the same month");
        }
        if (dateFrom.getYear() != dateEnd.getYear()) {
            throw new IllegalArgumentException("dateFrom and dateEnd must be in the same year");
        }
    }

    public static String generateCronForDayOfMonths(
            String cronExpression, CronType cronType, Set<Integer> dayOfMonths, int month, int year) {

        validateDayOfMonths(dayOfMonths);
        validateMonth(month);

        return generateCronForDayOfMonths(
                cronExpression, dialectFor(cronExpression, cronType), dayOfMonths, month, year);
    }

    static String generateCronForDayOfMonths(
            String cronExpression, CronDialect dialect, Set<Integer> dayOfMonths, int month, int year) {

        validateDayOfMonths(dayOfMonths);
        validateMonth(month);

        List<FieldExpression> sortedDays = new ArrayList<>();
        dayOfMonths.stream().sorted().forEach(day -> sortedDays.add(on(day)));

        FieldExpression daysOfMonth = sortedDays.size() == 1 ? sortedDays.getFirst() : and(sortedDays);

        return restrictDates(cronExpression, dialect, daysOfMonth, YearMonth.of(year, month));
    }

    private static void validateDayOfMonths(Set<Integer> dayOfMonths) {
        if (dayOfMonths == null || dayOfMonths.isEmpty()) {
            throw new IllegalArgumentException("dayOfMonths cannot be null or empty");
        }
        for (Integer day : dayOfMonths) {
            if (day == null || day < 1 || day > 31) {
                throw new IllegalArgumentException("dayOfMonths must contain values between 1 and 31");
            }
        }
    }

    private static void validateMonth(int month) {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("month must be between 1 and 12");
        }
    }

    private static CronDialect dialectFor(String cronExpression, CronType cronType) {
        Objects.requireNonNull(cronExpression, "cronExpression must not be null");
        return CronDialect.from(cronType);
    }

    private static String restrictDates(
            String expression, CronDialect dialect, FieldExpression daysOfMonth, YearMonth yearMonth) {

        Cron baseCron = parse(expression, dialect);
        CronBuilder builder = CronBuilder.cron(dialect.definition());

        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.SECOND);
        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.MINUTE);
        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.HOUR);

        builder.withDoM(daysOfMonth);
        builder.withMonth(on(yearMonth.getMonthValue()));

        if (baseCron.retrieve(CronFieldName.YEAR) != null) {
            builder.withYear(on(yearMonth.getYear()));
        }

        if (baseCron.retrieve(CronFieldName.DAY_OF_WEEK) != null) {
            if (dialect.replacesDayOfWeekWithQuestionMark()) {
                builder.withDoW(questionMark());
            } else {
                builder.withDoW(baseCron.retrieve(CronFieldName.DAY_OF_WEEK).getExpression());
            }
        }

        return builder.instance().asString();
    }

    private static void copyTimeFieldIfPresent(Cron source, CronBuilder builder, CronFieldName fieldName) {
        var field = source.retrieve(fieldName);
        if (field == null) {
            return;
        }
        switch (fieldName) {
            case SECOND -> builder.withSecond(field.getExpression());
            case MINUTE -> builder.withMinute(field.getExpression());
            case HOUR -> builder.withHour(field.getExpression());
            default -> throw new IllegalArgumentException("Unsupported time field: " + fieldName);
        }
    }
}
