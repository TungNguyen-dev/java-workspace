package tungnn.tutor.java.infra.pipeline;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class PipelineContext {

    private final String runId;
    private final Map<ContextKey<?>, Object> values = new ConcurrentHashMap<>();
    private final MetricsCollector metrics = new MetricsCollector();

    public PipelineContext(String runId) {
        this.runId = Objects.requireNonNull(runId, "runId must not be null");
    }

    public String runId() {
        return runId;
    }

    public MetricsCollector metrics() {
        return metrics;
    }

    public <T> PipelineContext put(ContextKey<T> key, T value) {
        values.put(key, Objects.requireNonNull(value, "value must not be null"));
        return this;
    }

    public <T> Optional<T> get(ContextKey<T> key) {
        return Optional.ofNullable(values.get(key)).map(key.type()::cast);
    }

    public <T> T require(ContextKey<T> key) {
        return get(key).orElseThrow(() -> new IllegalStateException("Missing context value: " + key.name()));
    }

    public <T> Optional<T> remove(ContextKey<T> key) {
        return Optional.ofNullable(values.remove(key)).map(key.type()::cast);
    }
}
