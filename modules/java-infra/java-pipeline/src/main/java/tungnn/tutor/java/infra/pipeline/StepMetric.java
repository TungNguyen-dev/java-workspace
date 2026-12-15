package tungnn.tutor.java.infra.pipeline;

import java.time.Duration;

public record StepMetric(String step, Status status, Duration elapsed) {

    public enum Status {
        OK,
        ERROR
    }
}
