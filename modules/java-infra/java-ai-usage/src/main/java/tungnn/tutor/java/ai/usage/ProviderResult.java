package tungnn.tutor.java.ai.usage;

import java.time.Duration;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;

public record ProviderResult(
        String providerId, Status status, UsageSnapshot snapshot, String error, Duration elapsed) {

    public enum Status {
        OK,
        NOT_CONFIGURED,
        ERROR
    }
}
