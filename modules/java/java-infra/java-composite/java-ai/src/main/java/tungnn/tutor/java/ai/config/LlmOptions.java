package tungnn.tutor.java.ai.config;

public record LlmOptions(String provider, String model, String effort, String temperature) {
    public static final String PROVIDER = "provider";
    public static final String MODEL = "model";
    public static final String EFFORT = "effort";
    public static final String TEMPERATURE = "temperature";

    public static final LlmOptions NONE = new LlmOptions(null, null, null, null);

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
