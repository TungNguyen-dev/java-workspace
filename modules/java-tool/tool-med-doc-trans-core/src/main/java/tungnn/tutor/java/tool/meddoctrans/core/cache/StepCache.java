package tungnn.tutor.java.tool.meddoctrans.core.cache;

import java.util.Optional;
import tungnn.tutor.java.tool.meddoctrans.core.Step;

public interface StepCache {

    Optional<CachedStep> find(Step step, String key);

    void save(Step step, String key, CachedStep entry);

    void evict(Step step, String key);
}
