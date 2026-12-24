package tungnn.tutor.java.tool.hub.app.job;

import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.app.run.RunStore;
import tungnn.tutor.java.tool.hub.app.ui.ResultView;

@Service
public class JobService {
    private static final Logger log = LoggerFactory.getLogger(JobService.class);
    static final int MAX_FINISHED_PER_OWNER = 20;
    static final Duration TTL = Duration.ofMinutes(30);
    private final ExecutorService executor = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("tool-job-", 0).factory());
    private final Map<String, Job> jobs = new LinkedHashMap<>();
    private final RunStore runs;
    private final Clock clock;
    private volatile boolean closing;

    @Autowired
    public JobService(RunStore runs) {
        this(runs, Clock.systemUTC());
    }

    JobService(RunStore runs, Clock clock) {
        this.runs = runs;
        this.clock = clock;
    }

    public Job submit(
            String owner,
            String toolId,
            Map<String, String> values,
            JobTask task,
            BiFunction<ToolResult, Long, ResultView> toView) {
        Job job = new Job(owner, toolId, values, clock);
        record(job, () -> runs.start(job.id(), owner, toolId, job.values(), job.startedAtMs()));
        synchronized (this) {
            evict();
            jobs.put(job.id(), job);
        }
        job.attach(executor.submit(() -> run(job, task, toView)));
        return job;
    }

    public synchronized Optional<Job> find(String owner, String jobId) {
        evict();
        return Optional.ofNullable(jobs.get(jobId)).filter(job -> job.owner().equals(owner));
    }

    public boolean cancel(String owner, String jobId) {
        Optional<Job> job = find(owner, jobId).filter(Job::cancel);
        job.ifPresent(cancelled -> save(cancelled, null));
        return job.isPresent();
    }

    public boolean resume(String owner, String jobId) {
        return find(owner, jobId).filter(Job::resume).isPresent();
    }

    @PreDestroy
    public void shutdown() {
        closing = true;
        executor.shutdownNow();
    }

    private void run(Job job, JobTask task, BiFunction<ToolResult, Long, ResultView> toView) {
        String toolId = job.toolId();
        try {
            ToolResult result = task.run(job);
            // a cancelled run must not leave its output behind in the download store
            if (!job.isRunning()) return;
            if (result == null) {
                fail(job, "The tool returned no result");
            } else if (!result.success()) {
                fail(job, result.message() == null ? "Tool reported an error" : result.message());
            } else {
                ResultView view = toView.apply(result, job.elapsedMs());
                // saved before the job is marked finished, so a page that sees it finished can rely on the history
                save(job, JobStatus.SUCCEEDED, null, view, result.data() instanceof ToolFile file ? file : null);
                if (!job.succeed(view)) save(job, null);
            }
        } catch (ToolException e) {
            if (!job.isRunning()) return;
            log.warn("Tool {} reported an error", toolId, e);
            fail(job, e.getMessage() == null ? "Tool reported an error" : e.getMessage());
        } catch (Exception e) {
            // after a cancel, failures caused by the interrupt are expected noise
            if (!job.isRunning()) return;
            log.error("Tool {} failed while running", toolId, e);
            fail(job, "Unexpected error: " + e);
        } catch (LinkageError e) {
            log.error("Tool {} has a library compatibility error", toolId, e);
            fail(job, "Plugin library compatibility error: " + e);
        } catch (Error e) {
            log.error("Tool {} crashed", toolId, e);
            fail(job, "Unexpected error: " + e);
            throw e;
        }
    }

    private void fail(Job job, String message) {
        if (job.fail(message)) save(job, null);
    }

    private void save(Job job, ToolFile file) {
        save(job, job.status(), job.error(), job.result(), file);
    }

    private void save(Job job, JobStatus status, String error, ResultView view, ToolFile file) {
        record(job, () -> runs.finish(job.id(), status, error, view, file));
    }

    // history is secondary: a storage failure must not change the outcome of a run
    private void record(Job job, Runnable write) {
        // runs cut off by a shutdown stay RUNNING and are reported as interrupted on the next start
        if (closing) return;
        try {
            write.run();
        } catch (RuntimeException e) {
            log.error("Cannot save the history of run {} of tool {}", job.id(), job.toolId(), e);
        }
    }

    private void evict() {
        long expiredBefore = clock.millis() - TTL.toMillis();
        jobs.values().removeIf(job -> !job.isRunning() && job.finishedAtMs() < expiredBefore);
        Map<String, Integer> finished = new LinkedHashMap<>();
        jobs.values().stream()
                .filter(job -> !job.isRunning())
                .forEach(job -> finished.merge(job.owner(), 1, Integer::sum));
        for (Iterator<Job> it = jobs.values().iterator(); it.hasNext(); ) {
            Job job = it.next();
            if (job.isRunning() || finished.get(job.owner()) == null) continue;
            if (finished.get(job.owner()) > MAX_FINISHED_PER_OWNER) {
                finished.merge(job.owner(), -1, Integer::sum);
                it.remove();
            }
        }
    }
}
