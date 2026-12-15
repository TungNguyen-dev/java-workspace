package tungnn.tutor.java.infra.pipeline;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class MetricsCollector {

    private final List<StepMetric> metrics = new CopyOnWriteArrayList<>();

    public void record(StepMetric metric) {
        metrics.add(metric);
    }

    public List<StepMetric> all() {
        return List.copyOf(metrics);
    }
}
