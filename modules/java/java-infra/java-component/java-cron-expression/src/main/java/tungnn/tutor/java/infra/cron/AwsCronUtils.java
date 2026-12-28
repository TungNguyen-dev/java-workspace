package tungnn.tutor.java.infra.cron;

import static com.cronutils.model.field.expression.FieldExpressionFactory.questionMark;

import com.cronutils.mapper.CronMapper;
import com.cronutils.model.Cron;
import com.cronutils.model.CronType;
import com.cronutils.model.SingleCron;
import com.cronutils.model.definition.CronConstraintsFactory;
import com.cronutils.model.definition.CronDefinition;
import com.cronutils.model.definition.CronDefinitionBuilder;
import com.cronutils.model.field.CronField;
import com.cronutils.model.field.CronFieldName;
import com.cronutils.model.field.expression.Always;
import com.cronutils.model.time.ExecutionTime;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AwsCronUtils {

    private static final int FIELD_COUNT = 6;
    private static final int MINUTE_INDEX = 0;
    private static final int HOUR_INDEX = 1;
    private static final int DAY_OF_WEEK_INDEX = 4;
    private static final int MAX_MINUTE = 59;
    private static final int MAX_HOUR = 23;
    private static final int UNIX_DAY_OF_WEEK_INDEX = 4;
    private static final int UNIX_SATURDAY = 6;

    private static final Pattern WRAPPER = Pattern.compile("(?i)cron\\((.*)\\)");
    private static final Pattern RANGE = Pattern.compile("(\\d{1,2})-(\\d{1,2})(/\\d+)?");
    private static final Pattern NTH_DAY_OF_WEEK = Pattern.compile("[0-9A-Za-z]+#[1-5]");
    private static final Pattern OPEN_STEP = Pattern.compile("(\\d+)/(\\d+)");
    private static final Pattern RANGE_TO_SEVEN = Pattern.compile("\\d+-7(/\\d+)?");

    private static final CronDefinition DEFINITION = CronDefinitionBuilder.defineCron()
            .withMinutes()
            .withValidRange(0, MAX_MINUTE)
            .withStrictRange()
            .and()
            .withHours()
            .withValidRange(0, MAX_HOUR)
            .withStrictRange()
            .and()
            .withDayOfMonth()
            .withValidRange(1, 31)
            .supportsL()
            .supportsW()
            .supportsLW()
            .supportsQuestionMark()
            .withStrictRange()
            .and()
            .withMonth()
            .withValidRange(1, 12)
            .withStrictRange()
            .and()
            .withDayOfWeek()
            .withValidRange(1, 7)
            .withMondayDoWValue(2)
            .supportsHash()
            .supportsL()
            .supportsQuestionMark()
            .withStrictRange()
            .and()
            .withYear()
            .withValidRange(1970, 2199)
            .withStrictRange()
            .and()
            .withCronValidation(CronConstraintsFactory.ensureEitherDayOfWeekOrDayOfMonth())
            .instance();

    private AwsCronUtils() {
        throw new UnsupportedOperationException("Cannot instantiate utility class");
    }

    public static CronDefinition definition() {
        return DEFINITION;
    }

    public static Cron parseAndValidate(String cronExpression) {
        String normalized = normalize(cronExpression);
        try {
            return CronUtils.parseAndValidate(normalized, DEFINITION);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            // cron-utils leaks index errors for some malformed fields such as a lone comma
            throw new IllegalArgumentException("Invalid AWS cron expression: " + cronExpression, e);
        }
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
        return executionTime(cronExpression).nextExecution(fromTime);
    }

    public static Optional<ZonedDateTime> getLastExecution(String cronExpression, ZonedDateTime fromTime) {
        return executionTime(cronExpression).lastExecution(fromTime);
    }

    public static Optional<Duration> getTimeToNextExecution(String cronExpression, ZonedDateTime fromTime) {
        return executionTime(cronExpression).timeToNextExecution(fromTime);
    }

    public static Optional<Duration> getTimeFromLastExecution(String cronExpression, ZonedDateTime fromTime) {
        return executionTime(cronExpression).timeFromLastExecution(fromTime);
    }

    public static String generateCronForDateRanges(String cronExpression, LocalDate dateFrom, LocalDate dateEnd) {
        return CronUtils.generateCronForDateRanges(normalize(cronExpression), DEFINITION, dateFrom, dateEnd);
    }

    public static String generateCronForDayOfMonths(
            String cronExpression, Set<Integer> dayOfMonths, int month, int year) {
        return CronUtils.generateCronForDayOfMonths(normalize(cronExpression), DEFINITION, dayOfMonths, month, year);
    }

    public static String toAwsExpression(String cronExpression) {
        parseAndValidate(cronExpression);
        return "cron(" + String.join(" ", fields(cronExpression)) + ")";
    }

    public static String toQuartz(String cronExpression) {
        parseAndValidate(cronExpression);
        // Both dialects share field syntax and weekday numbering; CronMapper cannot carry '#'
        String quartz = "0 " + normalize(cronExpression);
        CronUtils.parseAndValidate(quartz, CronType.QUARTZ);
        return quartz;
    }

    public static String fromQuartz(String quartzExpression) {
        Cron quartz = CronUtils.parseAndValidate(quartzExpression, CronType.QUARTZ);
        String second = quartz.retrieve(CronFieldName.SECOND).getExpression().asString();
        if (!"0".equals(second)) {
            throw new IllegalArgumentException("AWS cron has no seconds field; seconds must be 0, found: " + second);
        }
        String[] parts = quartzExpression.trim().split("\\s+");
        String year = parts.length > FIELD_COUNT ? parts[FIELD_COUNT] : "*";
        String aws = String.join(" ", parts[1], parts[2], parts[3], parts[4], parts[5], year);
        parseAndValidate(aws);
        return aws;
    }

    public static String toUnix(String cronExpression) {
        Cron cron = parseAndValidate(cronExpression);
        String year = cron.retrieve(CronFieldName.YEAR).getExpression().asString();
        if (!"*".equals(year)) {
            throw new IllegalArgumentException("UNIX cron has no year field; year must be *, found: " + year);
        }
        rejectSpecialChars(cron, CronFieldName.DAY_OF_MONTH);
        rejectSpecialChars(cron, CronFieldName.DAY_OF_WEEK);

        CronDefinition unix = CronDefinitionBuilder.instanceDefinitionFor(CronType.UNIX);
        String[] fields = new CronMapper(DEFINITION, unix, mapped -> mapped)
                .map(cron)
                .asString()
                .split(" ");
        fields[UNIX_DAY_OF_WEEK_INDEX] = closeSteps(fields[UNIX_DAY_OF_WEEK_INDEX]);
        return String.join(" ", fields);
    }

    public static String fromUnix(String unixExpression) {
        Cron unix = CronUtils.parseAndValidate(unixExpression, CronType.UNIX);
        rejectAmbiguousUnixDays(unix);
        CronDefinition source = CronDefinitionBuilder.instanceDefinitionFor(CronType.UNIX);
        String aws = new CronMapper(source, DEFINITION, AwsCronUtils::withQuestionMark)
                .map(unix)
                .asString();
        // The mapper does not re-check its own output
        parseAndValidate(aws);
        return aws;
    }

    private static Cron withQuestionMark(Cron cron) {
        CronFieldName unrestricted;
        if (cron.retrieve(CronFieldName.DAY_OF_WEEK).getExpression() instanceof Always) {
            unrestricted = CronFieldName.DAY_OF_WEEK;
        } else if (cron.retrieve(CronFieldName.DAY_OF_MONTH).getExpression() instanceof Always) {
            unrestricted = CronFieldName.DAY_OF_MONTH;
        } else {
            throw new IllegalArgumentException("AWS cron cannot restrict both day-of-month and day-of-week");
        }
        Map<CronFieldName, CronField> fields = cron.retrieveFieldsAsMap();
        var replaced = new ArrayList<CronField>();
        fields.forEach((name, field) -> replaced.add(
                name == unrestricted ? new CronField(name, questionMark(), field.getConstraints()) : field));
        return new SingleCron(cron.getCronDefinition(), replaced);
    }

    private static void rejectSpecialChars(Cron cron, CronFieldName fieldName) {
        String expression = cron.retrieve(fieldName).getExpression().asString();
        if (expression.contains("L") || expression.contains("W") || expression.contains("#")) {
            throw new IllegalArgumentException("UNIX cron does not support L, W or #, found: " + expression);
        }
    }

    // cron-utils reads a UNIX weekday step up to 7, which would add Sunday to e.g. 1/2
    private static String closeSteps(String dayOfWeek) {
        String[] tokens = dayOfWeek.split(",");
        for (int i = 0; i < tokens.length; i++) {
            Matcher step = OPEN_STEP.matcher(tokens[i]);
            if (step.matches()) {
                int from = Integer.parseInt(step.group(1));
                tokens[i] = from == UNIX_SATURDAY ? step.group(1) : from + "-" + UNIX_SATURDAY + "/" + step.group(2);
            }
        }
        return String.join(",", tokens);
    }

    // Sunday is both 0 and 7 in UNIX; the mapper would turn 0-7 into Sunday only
    private static void rejectAmbiguousUnixDays(Cron unix) {
        String dayOfWeek =
                unix.retrieve(CronFieldName.DAY_OF_WEEK).getExpression().asString();
        for (String token : dayOfWeek.split(",")) {
            if (OPEN_STEP.matcher(token).matches()
                    || RANGE_TO_SEVEN.matcher(token).matches()) {
                throw new IllegalArgumentException(
                        "UNIX weekday steps without an end and ranges ending in 7 are not supported: " + token);
            }
        }
    }

    private static ExecutionTime executionTime(String cronExpression) {
        return ExecutionTime.forCron(parseAndValidate(cronExpression));
    }

    private static String[] fields(String cronExpression) {
        Objects.requireNonNull(cronExpression, "cronExpression must not be null");
        String bare = cronExpression.trim();
        Matcher wrapper = WRAPPER.matcher(bare);
        if (wrapper.matches()) {
            bare = wrapper.group(1).trim();
        }
        return bare.split("\\s+");
    }

    private static String normalize(String cronExpression) {
        String[] fields = fields(cronExpression);
        String joined = String.join(" ", fields);
        // cron-utils would turn '|' into a composite cron, which AWS does not have
        if (joined.contains("|")) {
            throw new IllegalArgumentException("Invalid character '|' in AWS cron expression");
        }
        if (fields.length != FIELD_COUNT) {
            throw new IllegalArgumentException(
                    "AWS cron expression must have " + FIELD_COUNT + " fields, found: " + fields.length);
        }
        String dayOfWeek = fields[DAY_OF_WEEK_INDEX];
        if (dayOfWeek.contains("#") && !NTH_DAY_OF_WEEK.matcher(dayOfWeek).matches()) {
            throw new IllegalArgumentException(
                    "'#' must be the only day-of-week expression, with an instance from 1 to 5: " + dayOfWeek);
        }
        fields[MINUTE_INDEX] = unwrapRanges(fields[MINUTE_INDEX], MAX_MINUTE);
        fields[HOUR_INDEX] = unwrapRanges(fields[HOUR_INDEX], MAX_HOUR);
        return String.join(" ", fields);
    }

    // AWS accepts ranges that wrap around (20-2), cron-utils only accepts ascending ones
    private static String unwrapRanges(String field, int max) {
        String[] tokens = field.split(",", -1);
        for (int i = 0; i < tokens.length; i++) {
            Matcher range = RANGE.matcher(tokens[i]);
            if (!range.matches()) {
                continue;
            }
            int from = Integer.parseInt(range.group(1));
            int to = Integer.parseInt(range.group(2));
            if (from <= to || from > max) {
                continue;
            }
            if (range.group(3) != null) {
                throw new IllegalArgumentException("Wrap-around range with a step is not supported: " + tokens[i]);
            }
            tokens[i] = span(from, max) + "," + span(0, to);
        }
        return String.join(",", tokens);
    }

    private static String span(int from, int to) {
        return from == to ? String.valueOf(from) : from + "-" + to;
    }
}
