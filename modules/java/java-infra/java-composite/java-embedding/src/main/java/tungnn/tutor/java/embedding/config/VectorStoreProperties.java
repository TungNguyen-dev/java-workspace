package tungnn.tutor.java.embedding.config;

import java.time.Duration;
import java.util.Objects;
import java.util.function.UnaryOperator;
import tungnn.tutor.java.foundation.string.StringUtils;

public record VectorStoreProperties(
        VectorStoreType type,
        String baseUrl,
        String tenant,
        String database,
        String collection,
        boolean initializeSchema,
        Duration timeout) {
    // 8001 on purpose: 8000 is the default of the VLLM provider in LlmProvider
    public static final String DEFAULT_BASE_URL = "http://localhost:8001";
    public static final String DEFAULT_TENANT = "default_tenant";
    public static final String DEFAULT_DATABASE = "default_database";
    public static final String DEFAULT_COLLECTION = "java-embedding";
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(60);

    public VectorStoreProperties {
        type = Objects.requireNonNullElse(type, VectorStoreType.CHROMA);
        baseUrl = StringUtils.isBlank(baseUrl) ? DEFAULT_BASE_URL : baseUrl.strip();
        tenant = StringUtils.isBlank(tenant) ? DEFAULT_TENANT : tenant.strip();
        database = StringUtils.isBlank(database) ? DEFAULT_DATABASE : database.strip();
        collection = StringUtils.isBlank(collection) ? DEFAULT_COLLECTION : collection.strip();
        timeout = Objects.requireNonNullElse(timeout, DEFAULT_TIMEOUT);
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
    }

    public static VectorStoreProperties defaults() {
        return new VectorStoreProperties(null, null, null, null, null, true, null);
    }

    public VectorStoreProperties withCollection(String collection) {
        return new VectorStoreProperties(type, baseUrl, tenant, database, collection, initializeSchema, timeout);
    }

    public static VectorStoreProperties fromEnv() {
        return fromEnv(System::getenv);
    }

    public static VectorStoreProperties fromEnv(UnaryOperator<String> env) {
        var type = StringUtils.isBlank(env.apply("VECTOR_STORE_TYPE"))
                ? null
                : VectorStoreType.from(env.apply("VECTOR_STORE_TYPE"));
        return new VectorStoreProperties(
                type,
                env.apply("CHROMA_BASE_URL"),
                env.apply("CHROMA_TENANT"),
                env.apply("CHROMA_DATABASE"),
                env.apply("CHROMA_COLLECTION"),
                true,
                null);
    }
}
