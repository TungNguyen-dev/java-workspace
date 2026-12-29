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
import com.cronutils.model.definition.CronDefinition;
import com.cronutils.model.definition.CronDefinitionBuilder;
import com.cronutils.model.field.CronFieldName;
import com.cronutils.model.field.expression.FieldExpression;
import com.cronutils.model.field.value.SpecialChar;
import com.cronutils.model.time.ExecutionTime;
import com.cronutils.parser.CronParser;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class CronUtils {

    private CronUtils() {
        throw new UnsupportedOperationException("Cannot instantiate utility class");
    }

    public static Cron parseAndValidate(String cronExpression, CronType cronType) {
        Objects.requireNonNull(cronExpression, "cronExpression must not be null");
        Objects.requireNonNull(cronType, "cronType must not be null");
        return parseAndValidate(cronExpression, CronDefinitionBuilder.instanceDefinitionFor(cronType));
    }

    static Cron parseAndValidate(String cronExpression, CronDefinition definition) {
        CronParser parser = new CronParser(definition);
        Cron cron = parser.parse(cronExpression);
        cron.validate();
        return cron;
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
        Cron sourceCron = parseAndValidate(cronExpression, sourceType);
        return mapper.map(sourceCron).asString();
    }

    public static Optional<ZonedDateTime> getNextExecution(
            String cronExpression, CronType cronType, ZonedDateTime fromTime) {
        Cron cron = parseAndValidate(cronExpression, cronType);
        return ExecutionTime.forCron(cron).nextExecution(fromTime);
    }

    public static Optional<ZonedDateTime> getLastExecution(
            String cronExpression, CronType cronType, ZonedDateTime fromTime) {
        Cron cron = parseAndValidate(cronExpression, cronType);
        return ExecutionTime.forCron(cron).lastExecution(fromTime);
    }

    public static Optional<Duration> getTimeToNextExecution(
            String cronExpression, CronType cronType, ZonedDateTime fromTime) {
        Cron cron = parseAndValidate(cronExpression, cronType);
        return ExecutionTime.forCron(cron).timeToNextExecution(fromTime);
    }

    public static Optional<Duration> getTimeFromLastExecution(
            String cronExpression, CronType cronType, ZonedDateTime fromTime) {
        Cron cron = parseAndValidate(cronExpression, cronType);
        return ExecutionTime.forCron(cron).timeFromLastExecution(fromTime);
    }

    public static String generateCronForDateRanges(
            String cronExpression, CronType cronType, LocalDate dateFrom, LocalDate dateEnd) {

        validateDateRange(dateFrom, dateEnd);

        Cron baseCron = parseAndValidate(cronExpression, cronType);

        return restrictToDateRange(
                baseCron,
                CronDefinitionBuilder.instanceDefinitionFor(cronType),
                usesQuestionMarkDayOfWeek(cronType),
                dateFrom,
                dateEnd);
    }

    static String generateCronForDateRanges(
            String cronExpression, CronDefinition definition, LocalDate dateFrom, LocalDate dateEnd) {

        validateDateRange(dateFrom, dateEnd);

        Cron baseCron = parseAndValidate(cronExpression, definition);

        return restrictToDateRange(baseCron, definition, supportsQuestionMarkDayOfWeek(definition), dateFrom, dateEnd);
    }

    private static String restrictToDateRange(
            Cron baseCron,
            CronDefinition definition,
            boolean replaceDayOfWeekWithQuestionMark,
            LocalDate dateFrom,
            LocalDate dateEnd) {

        int startDay = dateFrom.getDayOfMonth();
        int endDay = dateEnd.getDayOfMonth();
        int month = dateFrom.getMonthValue();
        int year = dateFrom.getYear();

        FieldExpression daysOfMonth = (startDay == endDay) ? on(startDay) : between(startDay, endDay);

        return restrictDateFields(baseCron, definition, replaceDayOfWeekWithQuestionMark, daysOfMonth, month, year);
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

        Cron baseCron = parseAndValidate(cronExpression, cronType);

        return restrictToDaysOfMonth(
                baseCron,
                CronDefinitionBuilder.instanceDefinitionFor(cronType),
                usesQuestionMarkDayOfWeek(cronType),
                dayOfMonths,
                month,
                year);
    }

    static String generateCronForDayOfMonths(
            String cronExpression, CronDefinition definition, Set<Integer> dayOfMonths, int month, int year) {

        validateDayOfMonths(dayOfMonths);
        validateMonth(month);

        Cron baseCron = parseAndValidate(cronExpression, definition);

        return restrictToDaysOfMonth(
                baseCron, definition, supportsQuestionMarkDayOfWeek(definition), dayOfMonths, month, year);
    }

    private static String restrictToDaysOfMonth(
            Cron baseCron,
            CronDefinition definition,
            boolean replaceDayOfWeekWithQuestionMark,
            Set<Integer> dayOfMonths,
            int month,
            int year) {

        List<FieldExpression> sortedDays = new ArrayList<>();
        dayOfMonths.stream().sorted().forEach(day -> sortedDays.add(on(day)));

        FieldExpression daysOfMonth = sortedDays.size() == 1 ? sortedDays.getFirst() : and(sortedDays);

        return restrictDateFields(baseCron, definition, replaceDayOfWeekWithQuestionMark, daysOfMonth, month, year);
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

    private static boolean usesQuestionMarkDayOfWeek(CronType cronType) {
        return cronType == CronType.QUARTZ || cronType == CronType.SPRING;
    }

    private static boolean supportsQuestionMarkDayOfWeek(CronDefinition definition) {
        var dayOfWeek = definition.getFieldDefinition(CronFieldName.DAY_OF_WEEK);
        return dayOfWeek != null && dayOfWeek.getConstraints().getSpecialChars().contains(SpecialChar.QUESTION_MARK);
    }

    private static String restrictDateFields(
            Cron baseCron,
            CronDefinition definition,
            boolean replaceDayOfWeekWithQuestionMark,
            FieldExpression daysOfMonth,
            int month,
            int year) {

        CronBuilder builder = CronBuilder.cron(definition);

        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.SECOND);
        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.MINUTE);
        copyTimeFieldIfPresent(baseCron, builder, CronFieldName.HOUR);

        builder.withDoM(daysOfMonth);
        builder.withMonth(on(month));

        if (baseCron.retrieve(CronFieldName.YEAR) != null) {
            builder.withYear(on(year));
        }

        if (baseCron.retrieve(CronFieldName.DAY_OF_WEEK) != null) {
            if (replaceDayOfWeekWithQuestionMark) {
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
