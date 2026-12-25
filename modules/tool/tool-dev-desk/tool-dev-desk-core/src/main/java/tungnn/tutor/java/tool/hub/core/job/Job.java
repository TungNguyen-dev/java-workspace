package tungnn.tutor.java.tool.hub.core.job;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Future;
import tungnn.tutor.java.tool.hub.core.view.ResultView;

public final class Job {
    private final String id = UUID.randomUUID().toString();
    private final String owner;
    private final String toolId;
    private final Map<String, String> values;
    private final Clock clock;
    private final long startedAtMs;
    private JobStatus status = JobStatus.RUNNING;
    private ResultView result;
    private String error;
    private long finishedAtMs;
    private Future<?> future;
    private String awaitingMessage;

    Job(String owner, String toolId, Map<String, String> values, Clock clock) {
        this.owner = owner;
        this.toolId = toolId;
        this.values = new LinkedHashMap<>(values);
        this.clock = clock;
        this.startedAtMs = clock.millis();
    }

    public String id() {
        return id;
    }

    public String owner() {
        return owner;
    }

    public String toolId() {
        return toolId;
    }

    public Map<String, String> values() {
        return values;
    }

    public synchronized JobStatus status() {
        return status;
    }

    public synchronized boolean isRunning() {
        return status == JobStatus.RUNNING;
    }

    public synchronized ResultView result() {
        return result;
    }

    public synchronized String error() {
        return error;
    }

    public synchronized String awaitingMessage() {
        return awaitingMessage;
    }

    synchronized void awaitContinue(String message) throws InterruptedException {
        awaitingMessage = message;
        notifyAll();
        try {
            while (awaitingMessage != null && status == JobStatus.RUNNING) wait();
        } finally {
            awaitingMessage = null;
        }
        if (status != JobStatus.RUNNING) {
            // the tool still has to close its resources, which a pending interrupt would break
            Thread.interrupted();
            throw new InterruptedException("Job is no longer running");
        }
    }

    public synchronized void awaitSettled(Duration max) throws InterruptedException {
        long deadline = System.nanoTime() + max.toNanos();
        while (status == JobStatus.RUNNING && awaitingMessage == null) {
            long left = deadline - System.nanoTime();
            if (left <= 0) return;
            wait(Math.max(1, left / 1_000_000));
        }
    }

    synchronized boolean resume() {
        if (awaitingMessage == null) return false;
        awaitingMessage = null;
        notifyAll();
        return true;
    }

    long startedAtMs() {
        return startedAtMs;
    }

    public synchronized long elapsedMs() {
        return (status == JobStatus.RUNNING ? clock.millis() : finishedAtMs) - startedAtMs;
    }

    synchronized long finishedAtMs() {
        return finishedAtMs;
    }

    synchronized void attach(Future<?> task) {
        if (status == JobStatus.RUNNING) future = task;
    }

    synchronized boolean succeed(ResultView view) {
        return finish(JobStatus.SUCCEEDED, view, null);
    }

    synchronized boolean fail(String message) {
        return finish(JobStatus.FAILED, null, message);
    }

    synchronized boolean cancel() {
        Future<?> task = future;
        if (!finish(JobStatus.CANCELLED, null, "Cancelled by user")) return false;
        if (task != null) task.cancel(true);
        return true;
    }

    // Only the first outcome counts: a tool that ignores the interrupt must not overwrite a cancelled job
    private boolean finish(JobStatus outcome, ResultView view, String message) {
        if (status != JobStatus.RUNNING) return false;
        status = outcome;
        result = view;
        error = message;
        finishedAtMs = clock.millis();
        future = null;
        notifyAll();
        return true;
    }
}
