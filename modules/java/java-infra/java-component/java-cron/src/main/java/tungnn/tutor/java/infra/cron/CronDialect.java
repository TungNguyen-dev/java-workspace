package tungnn.tutor.java.infra.cron;

import com.cronutils.model.Cron;
import com.cronutils.model.CronType;
import com.cronutils.model.definition.CronDefinition;
import com.cronutils.model.definition.CronDefinitionBuilder;
import com.cronutils.model.field.CronFieldName;
import com.cronutils.parser.CronParser;
import java.util.Objects;

public enum CronDialect {
    UNIX(CronDefinitionBuilder.instanceDefinitionFor(CronType.UNIX)),
    CRON4J(CronDefinitionBuilder.instanceDefinitionFor(CronType.CRON4J)),
    QUARTZ(CronDefinitionBuilder.instanceDefinitionFor(CronType.QUARTZ)),
    SPRING(CronDefinitionBuilder.instanceDefinitionFor(CronType.SPRING)),
    SPRING53(CronDefinitionBuilder.instanceDefinitionFor(CronType.SPRING53)),
    AWS(AwsDialectUtils.DEFINITION) {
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

    CronDialect(CronDefinition definition) {
        this.definition = definition;
        this.parser = new CronParser(definition);
    }

    public CronDefinition definition() {
        return definition;
    }

    public boolean supportsYear() {
        return definition.getFieldDefinition(CronFieldName.YEAR) != null;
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
