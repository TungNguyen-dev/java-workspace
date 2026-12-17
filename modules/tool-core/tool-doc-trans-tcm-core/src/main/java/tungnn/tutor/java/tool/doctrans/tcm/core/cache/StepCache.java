package tungnn.tutor.java.tool.doctrans.tcm.core.cache;

import java.util.Optional;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;

public interface StepCache {

    Optional<CachedStep> find(StepId step, String key);

    void save(StepId step, String key, CachedStep entry);

    void evict(StepId step, String key);
}
