package tungnn.tutor.java.infra.cron;

import static com.cronutils.model.field.expression.FieldExpressionFactory.questionMark;

import com.cronutils.mapper.CronMapper;
import com.cronutils.model.Cron;
import com.cronutils.model.SingleCron;
import com.cronutils.model.definition.CronConstraintsFactory;
import com.cronutils.model.definition.CronDefinition;
import com.cronutils.model.definition.CronDefinitionBuilder;
import com.cronutils.model.field.CronField;
import com.cronutils.model.field.CronFieldName;
import com.cronutils.model.field.expression.Always;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class AwsDialectUtils {

    private static final int AWS_FIELD_COUNT = 6;
    private static final int AWS_MINUTE_INDEX = 0;
    private static final int AWS_HOUR_INDEX = 1;
    private static final int AWS_DAY_OF_WEEK_INDEX = 4;
    private static final int MAX_MINUTE = 59;
    private static final int MAX_HOUR = 23;
    private static final int UNIX_DAY_OF_WEEK_INDEX = 4;
    private static final int UNIX_SATURDAY = 6;

    private static final Pattern CRON_FUNCTION_WRAPPER = Pattern.compile("(?i)cron\\((.*)\\)");
    private static final Pattern NUMERIC_RANGE = Pattern.compile("(\\d{1,2})-(\\d{1,2})(/\\d+)?");
    private static final Pattern SINGLE_NTH_DAY_OF_WEEK = Pattern.compile("[0-9A-Za-z]+#[1-5]");
    private static final Pattern OPEN_ENDED_STEP = Pattern.compile("(\\d+)/(\\d+)");
    private static final Pattern RANGE_ENDING_ON_SUNDAY = Pattern.compile("\\d+-7(/\\d+)?");

    static final CronDefinition DEFINITION = CronDefinitionBuilder.defineCron()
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

    private AwsDialectUtils() {
        throw new UnsupportedOperationException("Cannot instantiate utility class");
    }

    static String toQuartz(String awsExpression) {
        String normalized = CronDialect.AWS.normalize(awsExpression);
        CronDialect.AWS.parseNormalized(normalized, awsExpression);
        String quartz = "0 " + normalized;
        CronDialect.QUARTZ.parse(quartz);
        return quartz;
    }

    static String fromQuartz(String quartzExpression) {
        Cron quartz = CronDialect.QUARTZ.parse(quartzExpression);
        String seconds = quartz.retrieve(CronFieldName.SECOND).getExpression().asString();
        if (!"0".equals(seconds)) {
            throw new IllegalArgumentException("AWS cron has no seconds field; seconds must be 0, found: " + seconds);
        }
        String[] quartzFields = quartzExpression.trim().split("\\s+");
        String year = quartzFields.length > AWS_FIELD_COUNT ? quartzFields[AWS_FIELD_COUNT] : "*";
        String aws = String.join(
                " ", quartzFields[1], quartzFields[2], quartzFields[3], quartzFields[4], quartzFields[5], year);
        CronDialect.AWS.parse(aws);
        return aws;
    }

    static String toUnix(String awsExpression) {
        Cron cron = CronDialect.AWS.parse(awsExpression);
        String year = cron.retrieve(CronFieldName.YEAR).getExpression().asString();
        if (!"*".equals(year)) {
            throw new IllegalArgumentException("UNIX cron has no year field; year must be *, found: " + year);
        }
        rejectUnixUnsupportedSpecialChars(cron, CronFieldName.DAY_OF_MONTH);
        rejectUnixUnsupportedSpecialChars(cron, CronFieldName.DAY_OF_WEEK);

        String[] fields = new CronMapper(DEFINITION, CronDialect.UNIX.definition(), mapped -> mapped)
                .map(cron)
                .asString()
                .split(" ");
        fields[UNIX_DAY_OF_WEEK_INDEX] = boundOpenStepsToSaturday(fields[UNIX_DAY_OF_WEEK_INDEX]);
        return String.join(" ", fields);
    }

    static String fromUnix(String unixExpression) {
        Cron unix = CronDialect.UNIX.parse(unixExpression);
        rejectOpenStepsAndRangesEndingOnSunday(unix);
        CronDefinition source = CronDialect.UNIX.definition();
        String aws = new CronMapper(source, DEFINITION, AwsDialectUtils::markUnrestrictedDayAsQuestionMark)
                .map(unix)
                .asString();
        revalidateMapperOutput(aws);
        return aws;
    }

    static String[] splitUnwrappedFields(String cronExpression) {
        Objects.requireNonNull(cronExpression, "cronExpression must not be null");
        String bare = cronExpression.trim();
        Matcher wrapper = CRON_FUNCTION_WRAPPER.matcher(bare);
        if (wrapper.matches()) {
            bare = wrapper.group(1).trim();
        }
        return bare.split("\\s+");
    }

    private static void rejectCompositeCronSeparator(String expression) {
        if (expression.contains("|")) {
            throw new IllegalArgumentException("Invalid character '|' in AWS cron expression");
        }
    }

    static String normalize(String cronExpression) {
        String[] fields = splitUnwrappedFields(cronExpression);
        rejectCompositeCronSeparator(String.join(" ", fields));
        if (fields.length != AWS_FIELD_COUNT) {
            throw new IllegalArgumentException(
                    "AWS cron expression must have " + AWS_FIELD_COUNT + " fields, found: " + fields.length);
        }
        String dayOfWeek = fields[AWS_DAY_OF_WEEK_INDEX];
        if (dayOfWeek.contains("#")
                && !SINGLE_NTH_DAY_OF_WEEK.matcher(dayOfWeek).matches()) {
            throw new IllegalArgumentException(
                    "'#' must be the only day-of-week expression, with an instance from 1 to 5: " + dayOfWeek);
        }
        fields[AWS_MINUTE_INDEX] = splitWrapAroundRanges(fields[AWS_MINUTE_INDEX], MAX_MINUTE);
        fields[AWS_HOUR_INDEX] = splitWrapAroundRanges(fields[AWS_HOUR_INDEX], MAX_HOUR);
        return String.join(" ", fields);
    }

    private static String splitWrapAroundRanges(String field, int fieldMaximum) {
        String[] tokens = field.split(",", -1);
        for (int i = 0; i < tokens.length; i++) {
            Matcher rangeMatch = NUMERIC_RANGE.matcher(tokens[i]);
            if (!rangeMatch.matches()) {
                continue;
            }
            int rangeStart = Integer.parseInt(rangeMatch.group(1));
            int rangeEnd = Integer.parseInt(rangeMatch.group(2));
            if (rangeStart <= rangeEnd || rangeStart > fieldMaximum) {
                continue;
            }
            if (rangeMatch.group(3) != null) {
                throw new IllegalArgumentException("Wrap-around range with a step is not supported: " + tokens[i]);
            }
            tokens[i] = formatRange(rangeStart, fieldMaximum) + "," + formatRange(0, rangeEnd);
        }
        return String.join(",", tokens);
    }

    private static String formatRange(int rangeStart, int rangeEnd) {
        return rangeStart == rangeEnd ? String.valueOf(rangeStart) : rangeStart + "-" + rangeEnd;
    }

    private static void revalidateMapperOutput(String awsExpression) {
        CronDialect.AWS.parse(awsExpression);
    }

    private static Cron markUnrestrictedDayAsQuestionMark(Cron cron) {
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

    private static void rejectUnixUnsupportedSpecialChars(Cron cron, CronFieldName fieldName) {
        String expression = cron.retrieve(fieldName).getExpression().asString();
        if (expression.contains("L") || expression.contains("W") || expression.contains("#")) {
            throw new IllegalArgumentException("UNIX cron does not support L, W or #, found: " + expression);
        }
    }

    private static String boundOpenStepsToSaturday(String dayOfWeek) {
        String[] tokens = dayOfWeek.split(",");
        for (int i = 0; i < tokens.length; i++) {
            Matcher step = OPEN_ENDED_STEP.matcher(tokens[i]);
            if (step.matches()) {
                int startDay = Integer.parseInt(step.group(1));
                tokens[i] = startDay == UNIX_SATURDAY
                        ? step.group(1)
                        : startDay + "-" + UNIX_SATURDAY + "/" + step.group(2);
            }
        }
        return String.join(",", tokens);
    }

    private static void rejectOpenStepsAndRangesEndingOnSunday(Cron unix) {
        String dayOfWeek =
                unix.retrieve(CronFieldName.DAY_OF_WEEK).getExpression().asString();
        for (String token : dayOfWeek.split(",")) {
            if (OPEN_ENDED_STEP.matcher(token).matches()
                    || RANGE_ENDING_ON_SUNDAY.matcher(token).matches()) {
                throw new IllegalArgumentException(
                        "UNIX weekday steps without an end and ranges ending in 7 are not supported: " + token);
            }
        }
    }
}
