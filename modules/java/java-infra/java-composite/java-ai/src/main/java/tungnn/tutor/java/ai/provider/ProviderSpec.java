package tungnn.tutor.java.ai.provider;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

record ProviderSpec(
        boolean openAiCompatible,
        Optional<String> defaultBaseUrl,
        boolean apiKeyRequired,
        Optional<String> apiKeyEnv,
        Optional<String> baseUrlEnv,
        Map<String, String> extraEnv,
        List<LlmModel> models,
        boolean takesEffort,
        Double maxTemperature) {

    ProviderSpec {
        extraEnv = Map.copyOf(extraEnv);
        models = List.copyOf(models);
    }

    static ProviderSpec nativeApi(String prefix) {
        return withPrefix(false, prefix);
    }

    static ProviderSpec openAiCompatible(String prefix) {
        return withPrefix(true, prefix);
    }

    private static ProviderSpec withPrefix(boolean openAiCompatible, String prefix) {
        return new ProviderSpec(
                openAiCompatible,
                Optional.empty(),
                true,
                Optional.of(prefix + "_API_KEY"),
                Optional.of(prefix + "_BASE_URL"),
                Map.of(),
                List.of(),
                openAiCompatible,
                openAiCompatible ? 2.0 : null);
    }

    ProviderSpec baseUrl(String value) {
        return new ProviderSpec(
                openAiCompatible,
                Optional.of(value),
                apiKeyRequired,
                apiKeyEnv,
                baseUrlEnv,
                extraEnv,
                models,
                takesEffort,
                maxTemperature);
    }

    ProviderSpec apiKeyOptional() {
        return new ProviderSpec(
                openAiCompatible,
                defaultBaseUrl,
                false,
                apiKeyEnv,
                baseUrlEnv,
                extraEnv,
                models,
                takesEffort,
                maxTemperature);
    }

    ProviderSpec apiKeyEnv(String name) {
        return new ProviderSpec(
                openAiCompatible,
                defaultBaseUrl,
                apiKeyRequired,
                Optional.ofNullable(name),
                baseUrlEnv,
                extraEnv,
                models,
                takesEffort,
                maxTemperature);
    }

    ProviderSpec baseUrlEnv(String name) {
        return new ProviderSpec(
                openAiCompatible,
                defaultBaseUrl,
                apiKeyRequired,
                apiKeyEnv,
                Optional.ofNullable(name),
                extraEnv,
                models,
                takesEffort,
                maxTemperature);
    }

    ProviderSpec extraEnv(String key, String envVar) {
        var merged = new LinkedHashMap<>(extraEnv);
        merged.put(key, envVar);
        return new ProviderSpec(
                openAiCompatible,
                defaultBaseUrl,
                apiKeyRequired,
                apiKeyEnv,
                baseUrlEnv,
                merged,
                models,
                takesEffort,
                maxTemperature);
    }

    ProviderSpec models(LlmModel... values) {
        return new ProviderSpec(
                openAiCompatible,
                defaultBaseUrl,
                apiKeyRequired,
                apiKeyEnv,
                baseUrlEnv,
                extraEnv,
                List.of(values),
                takesEffort,
                maxTemperature);
    }

    ProviderSpec effort() {
        return new ProviderSpec(
                openAiCompatible,
                defaultBaseUrl,
                apiKeyRequired,
                apiKeyEnv,
                baseUrlEnv,
                extraEnv,
                models,
                true,
                maxTemperature);
    }

    ProviderSpec temperature(Double max) {
        return new ProviderSpec(
                openAiCompatible,
                defaultBaseUrl,
                apiKeyRequired,
                apiKeyEnv,
                baseUrlEnv,
                extraEnv,
                models,
                takesEffort,
                max);
    }
}
