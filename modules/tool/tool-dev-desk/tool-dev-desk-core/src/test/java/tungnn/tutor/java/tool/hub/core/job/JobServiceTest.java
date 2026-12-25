package tungnn.tutor.java.tool.hub.core.job;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.hub.core.view.ResultView;

class JobServiceTest {
    private final MutableClock clock = new MutableClock();

    private FakeJobHistory runs;
    private JobService jobs;

    @BeforeEach
    void open() {
        runs = new FakeJobHistory();
        jobs = new JobService(runs, clock);
    }

    @AfterEach
    void shutdown() {
        jobs.shutdown();
    }

    @Test
    void keepsTheResultViewOfASuccessfulRun() throws Exception {
        Job job = submit("ann", () -> ToolResult.ok("done"));

        awaitFinished(job);

        assertEquals(JobStatus.SUCCEEDED, job.status());
        assertEquals("done", job.result().text());
        assertEquals("done", runs.outcome("ann", job.id()).result().text());
        assertNull(job.error());
    }

    @Test
    void reportsToolErrorsAndUnsuccessfulResults() throws Exception {
        Job thrown = submit("ann", () -> {
            throw new ToolException("bad input");
        });
        Job unsuccessful = submit("ann", () -> ToolResult.fail("nope"));
        Job crashed = submit("ann", () -> {
            throw new IllegalStateException("boom");
        });
        Job empty = submit("ann", () -> null);

        for (Job job : List.of(thrown, unsuccessful, crashed, empty)) {
            awaitFinished(job);
            assertEquals(JobStatus.FAILED, job.status());
        }
        assertEquals("bad input", thrown.error());
        assertEquals("nope", unsuccessful.error());
        assertEquals("Unexpected error: java.lang.IllegalStateException: boom", crashed.error());
        assertEquals("The tool returned no result", empty.error());
    }

    @Test
    void cancelInterruptsTheRunAndDiscardsItsLateResult() throws Exception {
        var started = new CountDownLatch(1);
        var interrupted = new CountDownLatch(1);
        Job job = submit("ann", () -> {
            started.countDown();
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                interrupted.countDown();
            }
            return ToolResult.ok("late");
        });
        assertTrue(started.await(5, TimeUnit.SECONDS));

        assertTrue(jobs.cancel("ann", job.id()));

        assertTrue(interrupted.await(5, TimeUnit.SECONDS));
        assertEquals(JobStatus.CANCELLED, job.status());
        assertEquals("Cancelled by user", job.error());
        assertNull(job.result());
        assertEquals(JobStatus.CANCELLED, runs.outcome("ann", job.id()).status());
    }

    @Test
    void waitsAtTheGateUntilResumed() throws Exception {
        Job job = submitGated(new CountDownLatch(1));
        awaitGate(job);
        assertEquals("ready?", job.awaitingMessage());
        assertTrue(!jobs.resume("bob", job.id()));

        assertTrue(jobs.resume("ann", job.id()));

        awaitFinished(job);
        assertEquals(JobStatus.SUCCEEDED, job.status());
        assertNull(job.awaitingMessage());
        assertTrue(!jobs.resume("ann", job.id()));
    }

    @Test
    void cancelReleasesAJobWaitingAtTheGate() throws Exception {
        var released = new CountDownLatch(1);
        Job job = submitGated(released);
        awaitGate(job);

        assertTrue(jobs.cancel("ann", job.id()));

        assertTrue(released.await(5, TimeUnit.SECONDS));
        assertEquals(JobStatus.CANCELLED, job.status());
    }

    private Job submitGated(CountDownLatch released) {
        return jobs.submit(
                "ann",
                "demo",
                Map.of(),
                running -> {
                    try {
                        running.awaitContinue("ready?");
                    } finally {
                        released.countDown();
                    }
                    return ToolResult.ok("done");
                },
                (result, ms) ->
                        new ResultView(ResultView.Kind.TEXT, "done", List.of(), List.of(), null, null, 0, null, ms));
    }

    private static void awaitGate(Job job) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (job.awaitingMessage() == null) {
            if (System.nanoTime() > deadline) fail("Job did not reach the gate in time");
            Thread.sleep(5);
        }
    }

    @Test
    void hidesJobsFromOtherOwners() {
        Job job = submit("ann", () -> ToolResult.ok("done"));

        assertTrue(jobs.find("bob", job.id()).isEmpty());
        assertTrue(!jobs.cancel("bob", job.id()));
        assertTrue(jobs.find("ann", job.id()).isPresent());
    }

    @Test
    void expiresFinishedJobsButKeepsRunningOnes() throws Exception {
        var release = new CountDownLatch(1);
        Job running = submit("ann", () -> {
            release.await();
            return ToolResult.ok("slow");
        });
        Job finished = submit("ann", () -> ToolResult.ok("done"));
        awaitFinished(finished);

        clock.advance(JobService.TTL.toMillis() + 1);

        assertTrue(jobs.find("ann", finished.id()).isEmpty());
        assertTrue(jobs.find("ann", running.id()).isPresent());
        release.countDown();
    }

    @Test
    void dropsTheOldestFinishedJobsOfAnOwnerOverTheLimit() throws Exception {
        Job first = submit("ann", () -> ToolResult.ok("0"));
        awaitFinished(first);
        Job other = submit("bob", () -> ToolResult.ok("other"));
        awaitFinished(other);
        Job last = first;
        for (int i = 1; i <= JobService.MAX_FINISHED_PER_OWNER; i++) {
            last = submit("ann", () -> ToolResult.ok("n"));
            awaitFinished(last);
        }

        assertTrue(jobs.find("ann", first.id()).isEmpty());
        assertTrue(jobs.find("ann", last.id()).isPresent());
        assertTrue(jobs.find("bob", other.id()).isPresent());
    }

    @Test
    void awaitSettledReturnsOnceTheJobFinishes() throws Exception {
        Job job = submit("ann", () -> ToolResult.ok("done"));

        job.awaitSettled(Duration.ofSeconds(5));

        assertEquals(JobStatus.SUCCEEDED, job.status());
    }

    @Test
    void awaitSettledReturnsAtTheGateAndOnTimeout() throws Exception {
        Job gated = submitGated(new CountDownLatch(1));

        gated.awaitSettled(Duration.ofSeconds(5));
        assertEquals("ready?", gated.awaitingMessage());
        assertTrue(gated.isRunning());

        Job slow = submit("ann", () -> {
            Thread.sleep(60_000);
            return ToolResult.ok("late");
        });
        long start = System.nanoTime();
        slow.awaitSettled(Duration.ofMillis(50));
        assertTrue(slow.isRunning());
        assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 5);
        jobs.cancel("ann", slow.id());
        jobs.cancel("ann", gated.id());
    }

    private Job submit(String owner, Callable<ToolResult> task) {
        BiFunction<ToolResult, Long, ResultView> toView = (result, ms) -> new ResultView(
                ResultView.Kind.TEXT, String.valueOf(result.data()), List.of(), List.of(), null, null, 0, null, ms);
        return jobs.submit(owner, "demo", Map.of(), job -> task.call(), toView);
    }

    private static void awaitFinished(Job job) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (job.isRunning()) {
            if (System.nanoTime() > deadline) fail("Job did not finish in time");
            Thread.sleep(5);
        }
    }

    private static final class FakeJobHistory implements JobHistory {
        private final Map<String, String> owners = new ConcurrentHashMap<>();
        private final Map<String, Outcome> outcomes = new ConcurrentHashMap<>();

        @Override
        public void start(String id, String owner, String toolId, Map<String, String> values, long startedAtMs) {
            owners.put(id, owner);
        }

        @Override
        public void finish(String id, JobStatus status, String error, ResultView result, ToolFile file) {
            outcomes.put(id, new Outcome(status, result));
        }

        Outcome outcome(String owner, String id) {
            assertEquals(owner, owners.get(id));
            return outcomes.get(id);
        }

        private record Outcome(JobStatus status, ResultView result) {}
    }

    private static final class MutableClock extends Clock {
        private volatile long millis = 1_000_000;

        void advance(long delta) {
            millis += delta;
        }

        @Override
        public Instant instant() {
            return Instant.ofEpochMilli(millis);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
