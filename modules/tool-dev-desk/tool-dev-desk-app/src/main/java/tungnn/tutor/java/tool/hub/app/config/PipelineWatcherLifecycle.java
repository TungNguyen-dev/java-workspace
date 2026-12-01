package tungnn.tutor.java.tool.hub.app.config;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import tungnn.tutor.java.tool.hub.core.pipeline.PipelineService;

public class PipelineWatcherLifecycle implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(PipelineWatcherLifecycle.class);
    private static final long PERIOD_SECONDS = 2;
    private final HubProperties props;
    private final PipelineService service;
    private ScheduledExecutorService executor;

    public PipelineWatcherLifecycle(HubProperties props, PipelineService service) {
        this.props = props;
        this.service = service;
    }

    @Override
    public synchronized void start() {
        if (!props.watch() || isRunning()) return;
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "pipeline-watcher");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(this::poll, PERIOD_SECONDS, PERIOD_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public synchronized void stop() {
        if (executor != null) executor.shutdownNow();
        executor = null;
    }

    @Override
    public synchronized boolean isRunning() {
        return executor != null;
    }

    private void poll() {
        try {
            service.reloadIfChanged();
        } catch (RuntimeException e) {
            // an escaping exception would silently cancel the schedule
            log.warn("Unable to reload pipelines", e);
        }
    }
}
