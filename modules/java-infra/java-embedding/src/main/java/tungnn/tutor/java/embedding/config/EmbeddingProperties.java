package tungnn.tutor.java.embedding.config;

import java.time.Duration;
import java.util.Objects;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.core.lib.string.StringUtils;

public record EmbeddingProperties(
        EmbeddingProvider provider, String baseUrl, String model, Integer dimensions, Duration timeout) {
    public static final String DEFAULT_BASE_URL = "http://localhost:11434";
    public static final String DEFAULT_MODEL = "nomic-embed-text";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(120);

    public EmbeddingProperties {
        provider = Objects.requireNonNullElse(provider, EmbeddingProvider.OLLAMA);
        baseUrl = StringUtils.isBlank(baseUrl) ? DEFAULT_BASE_URL : baseUrl.strip();
        model = StringUtils.isBlank(model) ? DEFAULT_MODEL : model.strip();
        timeout = Objects.requireNonNullElse(timeout, DEFAULT_TIMEOUT);
        if (dimensions != null && dimensions < 1) {
            throw new IllegalArgumentException("dimensions must be positive");
        }
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
    }

    public static EmbeddingProperties defaults() {
        return new EmbeddingProperties(null, null, null, null, null);
    }

    public static EmbeddingProperties fromEnv() {
        return fromEnv(System::getenv);
    }

    public static EmbeddingProperties fromEnv(UnaryOperator<String> env) {
        var baseUrl = StringUtils.isNotBlank(env.apply("EMBEDDING_BASE_URL"))
                ? env.apply("EMBEDDING_BASE_URL")
                : env.apply("OLLAMA_NATIVE_BASE_URL");
        var provider = StringUtils.isBlank(env.apply("EMBEDDING_PROVIDER"))
                ? null
                : EmbeddingProvider.from(env.apply("EMBEDDING_PROVIDER"));
        var dimensions = StringUtils.isBlank(env.apply("EMBEDDING_DIMENSIONS"))
                ? null
                : Integer.valueOf(env.apply("EMBEDDING_DIMENSIONS").strip());
        return new EmbeddingProperties(
                provider, baseUrl, env.apply("EMBEDDING_MODEL"), dimensions, null);
    }
}
