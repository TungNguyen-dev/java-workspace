package tungnn.tutor.java.ai.usage.spi;

import java.util.Set;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.model.UsageSnapshot;

public interface UsageProvider {

    String id();

    String displayName();

    Set<UsageCapability> capabilities();

    String configHint();

    boolean isConfigured(UsageContext ctx);

    UsageSnapshot fetch(UsageQuery query, UsageContext ctx) throws UsageException;
}
