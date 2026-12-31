package tungnn.tutor.java.ai.config;

import java.util.List;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.foundation.cli.ParsedArgs;

public record LlmOptions(String provider, String model, String effort, String temperature) {
    public static final String PROVIDER = "provider";
    public static final String MODEL = "model";
    public static final String EFFORT = "effort";
    public static final String TEMPERATURE = "temperature";

    public static final List<String> FIELDS = List.of(PROVIDER, MODEL, EFFORT, TEMPERATURE);

    public static final LlmOptions NONE = new LlmOptions(null, null, null, null);

    public static LlmOptions from(ParsedArgs parsed) {
        return from(parsed, UnaryOperator.identity());
    }

    public static LlmOptions from(ParsedArgs parsed, UnaryOperator<String> optionOfField) {
        return new LlmOptions(
                parsed.value(optionOfField.apply(PROVIDER)),
                parsed.value(optionOfField.apply(MODEL)),
                parsed.value(optionOfField.apply(EFFORT)),
                parsed.value(optionOfField.apply(TEMPERATURE)));
    }

    public static boolean isField(String name) {
        return PROVIDER.equals(name) || MODEL.equals(name) || EFFORT.equals(name) || TEMPERATURE.equals(name);
    }

    public static boolean isOption(String argument) {
        return argument != null && argument.startsWith("--") && isField(argument.substring(2));
    }

    public LlmOptions with(String field, String value) {
        return switch (field) {
            case PROVIDER -> new LlmOptions(value, model, effort, temperature);
            case MODEL -> new LlmOptions(provider, value, effort, temperature);
            case EFFORT -> new LlmOptions(provider, model, value, temperature);
            case TEMPERATURE -> new LlmOptions(provider, model, effort, value);
            default -> throw new IllegalArgumentException("Unknown LLM field '" + field + "'");
        };
    }

    public LlmOptions withOption(String argument, String value) {
        return with(argument.substring(2), value);
    }

    public LlmSettings settings() {
        return LlmSettings.of(provider, model, effort, temperature);
    }

    public LlmSettings settings(LlmSettings fallback) {
        return fallback == null ? settings() : LlmSettings.resolve(provider, model, effort, temperature, fallback);
    }
}
