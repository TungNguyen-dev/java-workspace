package tungnn.tutor.java.infra.cron;

import static com.cronutils.model.field.expression.FieldExpressionFactory.and;
import static com.cronutils.model.field.expression.FieldExpressionFactory.between;
import static com.cronutils.model.field.expression.FieldExpressionFactory.on;
import static com.cronutils.model.field.expression.FieldExpressionFactory.questionMark;

import com.cronutils.builder.CronBuilder;
import com.cronutils.descriptor.CronDescriptor;
import com.cronutils.mapper.CronMapper;
import com.cronutils.model.Cron;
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
import java.util.stream.Stream;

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

    public static boolean isValid(String expression, CronDialect dialect) {
        Objects.requireNonNull(dialect, "dialect must not be null");
        if (expression == null) {
            return false;
        }
        try {
            parse(expression, dialect);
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

    public static String describe(String expression, CronDialect dialect, Locale locale) {
        return describe(parse(expression, dialect), locale);
    }

    public static String describe(String expression, CronDialect dialect) {
        return describe(expression, dialect, Locale.getDefault());
    }

    public static Optional<ZonedDateTime> nextExecution(
            String expression, CronDialect dialect, ZonedDateTime referenceTime) {
        requireReferenceTime(referenceTime);
        return evaluate(expression, dialect, time -> time.nextExecution(referenceTime));
    }

    public static Optional<ZonedDateTime> lastExecution(
            String expression, CronDialect dialect, ZonedDateTime referenceTime) {
        requireReferenceTime(referenceTime);
        return evaluate(expression, dialect, time -> time.lastExecution(referenceTime));
    }

    public static Optional<Duration> timeUntilNextExecution(
            String expression, CronDialect dialect, ZonedDateTime referenceTime) {
        requireReferenceTime(referenceTime);
        return evaluate(expression, dialect, time -> time.timeToNextExecution(referenceTime));
    }

    public static Optional<Duration> timeSinceLastExecution(
            String expression, CronDialect dialect, ZonedDateTime referenceTime) {
        requireReferenceTime(referenceTime);
        return evaluate(expression, dialect, time -> time.timeFromLastExecution(referenceTime));
    }

    public static List<ZonedDateTime> nextExecutions(
            String expression, CronDialect dialect, ZonedDateTime referenceTime, int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative: " + count);
        }
        requireReferenceTime(referenceTime);
        ExecutionTime executionTime = executionTimeOf(expression, dialect);
        return Stream.iterate(
                        executionTime.nextExecution(referenceTime),
                        Optional::isPresent,
                        previous -> executionTime.nextExecution(previous.orElseThrow()))
                .limit(count)
                .map(Optional::orElseThrow)
                .toList();
    }

    private static void requireReferenceTime(ZonedDateTime referenceTime) {
        Objects.requireNonNull(referenceTime, "referenceTime must not be null");
    }

    public static String restrictToDateRange(
            String expression, CronDialect dialect, LocalDate dateFrom, LocalDate dateEnd) {

        validateDateRange(dateFrom, dateEnd);

        int startDay = dateFrom.getDayOfMonth();
        int endDay = dateEnd.getDayOfMonth();
        FieldExpression daysOfMonth = (startDay == endDay) ? on(startDay) : between(startDay, endDay);

        return restrictDates(expression, dialect, daysOfMonth, YearMonth.from(dateFrom));
    }

    public static String restrictToDaysOfMonth(
            String expression, CronDialect dialect, Set<Integer> days, YearMonth yearMonth) {

        validateDaysOfMonth(days);
        Objects.requireNonNull(yearMonth, "yearMonth must not be null");
        requireDaysExistIn(days, yearMonth);

        List<FieldExpression> sortedDays = new ArrayList<>();
        days.stream().sorted().forEach(day -> sortedDays.add(on(day)));

        FieldExpression daysOfMonth = sortedDays.size() == 1 ? sortedDays.getFirst() : and(sortedDays);

        return restrictDates(expression, dialect, daysOfMonth, yearMonth);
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

    private static void validateDaysOfMonth(Set<Integer> days) {
        if (days == null || days.isEmpty()) {
            throw new IllegalArgumentException("dayOfMonths cannot be null or empty");
        }
        for (Integer day : days) {
            if (day == null) {
                throw new IllegalArgumentException("daysOfMonth must not contain null");
            }
            if (day < 1 || day > 31) {
                throw new IllegalArgumentException("dayOfMonths must contain values between 1 and 31");
            }
        }
    }

    private static void requireDaysExistIn(Set<Integer> days, YearMonth yearMonth) {
        List<Integer> missingDays =
                days.stream().filter(day -> !yearMonth.isValidDay(day)).sorted().toList();
        if (!missingDays.isEmpty()) {
            throw new IllegalArgumentException("Days " + missingDays + " do not exist in " + yearMonth);
        }
    }

    private static String restrictDates(
            String expression, CronDialect dialect, FieldExpression daysOfMonth, YearMonth yearMonth) {

        Cron baseCron = parse(expression, dialect);
        if (!dialect.supportsYear()) {
            throw new IllegalArgumentException("Cannot pin a year: " + dialect + " cron has no year field");
        }
        CronBuilder builder = CronBuilder.cron(dialect.definition());

        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.SECOND);
        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.MINUTE);
        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.HOUR);

        builder.withDoM(daysOfMonth);
        builder.withMonth(on(yearMonth.getMonthValue()));

        builder.withYear(on(yearMonth.getYear()));
        builder.withDoW(questionMark());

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
