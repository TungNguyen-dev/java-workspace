package tungnn.tutor.java.tool.hub.core.job;

import java.nio.file.Path;
import org.slf4j.Logger;
import tungnn.tutor.java.tool.hub.api.ToolContext;

public record JobToolContext(ToolContext delegate, Job job) implements ToolContext {

    @Override
    public Logger logger() {
        return delegate.logger();
    }

    @Override
    public Path dataDir() {
        return delegate.dataDir();
    }

    @Override
    public void awaitContinue(String message) throws InterruptedException {
        job.awaitContinue(message);
    }
}
