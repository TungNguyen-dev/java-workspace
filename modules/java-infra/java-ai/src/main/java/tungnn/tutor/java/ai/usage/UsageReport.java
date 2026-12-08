package tungnn.tutor.java.ai.usage;

import java.util.List;
import tungnn.tutor.java.ai.usage.model.UsageQuery;

public record UsageReport(UsageQuery query, List<ProviderResult> results) {

    public UsageReport {
        results = List.copyOf(results);
    }

    public boolean hasErrors() {
        return results.stream().anyMatch(r -> r.status() == ProviderResult.Status.ERROR);
    }
}
