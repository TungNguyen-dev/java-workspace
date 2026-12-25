package tungnn.tutor.java.tool.hub.app.run;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.core.job.JobStatus;
import tungnn.tutor.java.tool.hub.core.view.ResultView;

class RunStoreTest {
    private static final Instant NOW = Instant.parse("2026-06-01T00:00:00Z");

    @TempDir
    private Path dir;

    @Test
    void keepsRunsAndTheirFilesAcrossRestarts() {
        var view = new ResultView(ResultView.Kind.FILE, null, List.of(), List.of(), "token", "out.docx", 3, "note", 12);
        RunStore store = open(NOW);
        store.start("1", "ann", "demo", Map.of("lang", "vi"), NOW.toEpochMilli());
        store.finish(
                "1", JobStatus.SUCCEEDED, null, view, new ToolFile("out.docx", "text/plain", new byte[] {1, 2, 3}));
        store.close();

        RunStore reopened = open(NOW);

        Run run = reopened.find("ann", "1").orElseThrow();
        assertEquals(JobStatus.SUCCEEDED, run.status());
        assertEquals(Map.of("lang", "vi"), run.values());
        assertEquals(view, run.result());
        assertArrayEquals(
                new byte[] {1, 2, 3}, reopened.file("ann", "1").orElseThrow().content());
        assertEquals(
                "out.docx", reopened.list("ann", null, null, 0, 10).getFirst().filename());
        assertTrue(reopened.find("bob", "1").isEmpty());
        assertTrue(reopened.file("bob", "1").isEmpty());
        assertTrue(reopened.list("bob", null, null, 0, 10).isEmpty());
        reopened.close();
    }

    @Test
    void marksRunsLeftRunningAsInterrupted() {
        RunStore store = open(NOW);
        store.start("1", "ann", "demo", Map.of(), NOW.toEpochMilli());
        store.close();

        RunStore reopened = open(NOW);

        Run run = reopened.find("ann", "1").orElseThrow();
        assertEquals(JobStatus.FAILED, run.status());
        assertEquals("Interrupted by an application restart", run.error());
        reopened.close();
    }

    @Test
    void dropsRunsOlderThanTheRetention() {
        RunStore store = open(NOW);
        store.start("old", "ann", "demo", Map.of(), NOW.toEpochMilli());
        store.finish("old", JobStatus.SUCCEEDED, null, null, null);
        store.close();

        RunStore later = open(NOW.plus(RunStore.RETENTION).plus(Duration.ofMinutes(1)));

        assertTrue(later.list("ann", null, null, 0, 10).isEmpty());
        later.close();
    }

    @Test
    void filtersRunsByToolAndStatus() {
        RunStore store = open(NOW);
        store.start("1", "ann", "demo", Map.of(), NOW.toEpochMilli());
        store.finish("1", JobStatus.SUCCEEDED, null, null, null);
        store.start("2", "ann", "other", Map.of(), NOW.toEpochMilli());
        store.finish("2", JobStatus.FAILED, "boom", null, null);

        assertEquals("1", store.list("ann", "demo", null, 0, 10).getFirst().id());
        assertEquals(
                "2", store.list("ann", null, JobStatus.FAILED, 0, 10).getFirst().id());
        assertTrue(store.list("ann", "demo", JobStatus.FAILED, 0, 10).isEmpty());
        assertEquals(List.of("demo", "other"), store.toolIds("ann"));
        assertTrue(store.toolIds("bob").isEmpty());
        store.close();
    }

    @Test
    void readsResultsStoredBeforeThePartialFlagExisted() throws Exception {
        var json = JsonMapper.builder().build();

        var view = json.readValue(
                "{\"kind\":\"TEXT\",\"text\":\"x\",\"columns\":[],\"rows\":[],\"size\":0,\"elapsedMs\":1}",
                ResultView.class);

        assertEquals("x", view.text());
        assertTrue(view.partial() == null);
    }

    private RunStore open(Instant now) {
        return new RunStore(dir.resolve("runs.db"), JsonMapper.builder().build(), Clock.fixed(now, ZoneOffset.UTC));
    }
}
