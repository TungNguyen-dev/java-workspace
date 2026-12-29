package tungnn.tutor.java.infra.cron;

import com.cronutils.model.Cron;
import com.cronutils.model.CronType;
import com.cronutils.model.definition.CronDefinition;
import com.cronutils.model.definition.CronDefinitionBuilder;
import com.cronutils.model.field.CronFieldName;
import com.cronutils.parser.CronParser;
import java.util.Objects;

public enum CronDialect {
    UNIX(CronDefinitionBuilder.instanceDefinitionFor(CronType.UNIX), false),
    CRON4J(CronDefinitionBuilder.instanceDefinitionFor(CronType.CRON4J), false),
    QUARTZ(CronDefinitionBuilder.instanceDefinitionFor(CronType.QUARTZ), true),
    SPRING(CronDefinitionBuilder.instanceDefinitionFor(CronType.SPRING), true),
    SPRING53(CronDefinitionBuilder.instanceDefinitionFor(CronType.SPRING53), false),
    AWS(AwsDialectUtils.DEFINITION, true) {
        @Override
        String normalize(String expression) {
            return AwsDialectUtils.normalize(expression);
        }

        @Override
        Cron parseNormalized(String normalized, String originalExpression) {
            try {
                return super.parseNormalized(normalized, originalExpression);
            } catch (IllegalArgumentException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Invalid AWS cron expression: " + originalExpression, e);
            }
        }
    };

    private final CronDefinition definition;
    private final CronParser parser;
    private final boolean replacesDayOfWeekWithQuestionMark;

    CronDialect(CronDefinition definition, boolean replacesDayOfWeekWithQuestionMark) {
        this.definition = definition;
        this.parser = new CronParser(definition);
        this.replacesDayOfWeekWithQuestionMark = replacesDayOfWeekWithQuestionMark;
    }

    public CronDefinition definition() {
        return definition;
    }

    public boolean supportsYear() {
        return definition.getFieldDefinition(CronFieldName.YEAR) != null;
    }

    public boolean replacesDayOfWeekWithQuestionMark() {
        return replacesDayOfWeekWithQuestionMark;
    }

    static CronDialect from(CronType cronType) {
        Objects.requireNonNull(cronType, "cronType must not be null");
        return switch (cronType) {
            case UNIX -> UNIX;
            case CRON4J -> CRON4J;
            case QUARTZ -> QUARTZ;
            case SPRING -> SPRING;
            case SPRING53 -> SPRING53;
        };
    }

    String normalize(String expression) {
        return Objects.requireNonNull(expression, "cronExpression must not be null");
    }

    Cron parse(String expression) {
        return parseNormalized(normalize(expression), expression);
    }

    Cron parseNormalized(String normalized, String originalExpression) {
        Cron cron = parser.parse(normalized);
        cron.validate();
        return cron;
    }
}
