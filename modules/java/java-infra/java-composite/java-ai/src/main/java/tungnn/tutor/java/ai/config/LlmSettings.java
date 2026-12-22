package tungnn.tutor.java.ai.config;

import java.util.Objects;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.ai.provider.LlmEffort;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;

public record LlmSettings(LlmProvider provider, LlmModel model, LlmEffort effort, Double temperature) {
    public static final String PROVIDER_SUFFIX = "_PROVIDER";
    public static final String MODEL_SUFFIX = "_MODEL";
    public static final String EFFORT_SUFFIX = "_EFFORT";
    public static final String TEMPERATURE_SUFFIX = "_TEMPERATURE";

    public LlmSettings {
        Objects.requireNonNull(provider, "provider must not be null");
        Objects.requireNonNull(model, "model must not be null");
        if (!provider.supports(model)) {
            throw new IllegalArgumentException(provider.cliName()
                    + " does not run "
                    + model.key()
                    + ", expected one of "
                    + provider.models().stream().map(LlmModel::key).toList());
        }
        if (effort != null) {
            if (!provider.takesEffort()) {
                throw new IllegalArgumentException(provider.cliName() + " does not take an effort");
            }
            if (!model.supports(effort)) {
                throw new IllegalArgumentException(model.key()
                        + " does not take the effort '"
                        + effort.key()
                        + "', expected one of "
                        + model.efforts().stream().map(LlmEffort::key).sorted().toList());
            }
        }
        if (temperature != null) {
            var max = provider.maxTemperature();
            if (max == null) {
                throw new IllegalArgumentException(provider.cliName() + " does not take a temperature");
            }
            if (temperature < 0 || temperature > max) {
                throw new IllegalArgumentException(
                        "Temperature " + temperature + " is outside 0.." + max + " for " + provider.cliName());
            }
        }
    }

    public LlmSettings(LlmProvider provider, LlmModel model) {
        this(provider, model, null, null);
    }

    public static LlmSettings of(String provider, String model, String effort, String temperature) {
        return resolve(provider, model, effort, temperature, null);
    }

    public static LlmSettings resolve(
            String provider, String model, String effort, String temperature, LlmSettings fallback) {
        var providerText = blankToNull(provider);
        var modelText = blankToNull(model);
        var effortText = blankToNull(effort);
        var temperatureText = blankToNull(temperature);
        if (fallback == null && providerText == null && modelText == null) {
            if (effortText == null && temperatureText == null) {
                return null;
            }
            throw new IllegalArgumentException(
                    "LLM provider and model must be set along with the effort or temperature");
        }
        if (providerText == null && fallback == null) {
            throw new IllegalArgumentException("LLM provider is missing, set it next to the model '"
                    + modelText
                    + "' (expected one of "
                    + LlmProvider.keys()
                    + ")");
        }
        if (modelText == null && fallback == null) {
            throw new IllegalArgumentException("LLM model is missing for the provider '"
                    + providerText
                    + "' (expected one of "
                    + LlmModel.keys()
                    + ")");
        }
        var resolvedProvider = providerText == null ? fallback.provider() : LlmProvider.from(providerText);
        var resolvedModel = modelText == null ? fallback.model() : LlmModel.of(modelText);
        var resolvedEffort =
                effortText == null ? effortOf(fallback, resolvedProvider, resolvedModel) : LlmEffort.of(effortText);
        var resolvedTemperature =
                temperatureText == null ? temperatureOf(fallback, resolvedProvider) : parseTemperature(temperatureText);
        return new LlmSettings(resolvedProvider, resolvedModel, resolvedEffort, resolvedTemperature);
    }

    public static LlmSettings fromEnv(UnaryOperator<String> env, String prefix) {
        return fromEnv(env, prefix, null);
    }

    public static LlmSettings fromEnv(UnaryOperator<String> env, String prefix, LlmSettings fallback) {
        return resolve(
                env.apply(prefix + PROVIDER_SUFFIX),
                env.apply(prefix + MODEL_SUFFIX),
                env.apply(prefix + EFFORT_SUFFIX),
                env.apply(prefix + TEMPERATURE_SUFFIX),
                fallback);
    }

    public static void requireNoLegacy(UnaryOperator<String> env, String name, String replacement) {
        var value = env.apply(name);
        if (value != null && !value.isBlank()) {
            throw new IllegalArgumentException(name + " is no longer supported, use " + replacement);
        }
    }

    public String modelId() {
        return model.id();
    }

    public LlmSettings asChat() {
        return provider.isEngine() ? new LlmSettings(provider.asChat(), model, effort, null) : this;
    }

    public LlmSettings withEffort(LlmEffort newEffort) {
        return new LlmSettings(provider, model, newEffort, temperature);
    }

    private static LlmEffort effortOf(LlmSettings fallback, LlmProvider provider, LlmModel model) {
        if (fallback == null || fallback.effort() == null) {
            return null;
        }
        return provider.takesEffort() && model.supports(fallback.effort()) ? fallback.effort() : null;
    }

    private static Double temperatureOf(LlmSettings fallback, LlmProvider provider) {
        if (fallback == null || fallback.temperature() == null || provider.maxTemperature() == null) {
            return null;
        }
        return fallback.temperature() <= provider.maxTemperature() ? fallback.temperature() : null;
    }

    private static Double parseTemperature(String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid temperature '" + text + "', expected a number", e);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    @Override
    public String toString() {
        var text = provider.cliName() + ":" + model.id();
        if (effort != null) {
            text += "@" + effort.key();
        }
        return temperature == null ? text : text + "~" + temperature;
    }
}
