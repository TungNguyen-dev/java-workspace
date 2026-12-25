package tungnn.tutor.java.tool.hub.app.run;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import tungnn.tutor.java.tool.hub.core.job.JobStatus;

public record RunSummary(
        String id,
        String toolId,
        JobStatus status,
        long startedAtMs,
        Long finishedAtMs,
        String error,
        String filename) {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public String startedLabel() {
        return TIME.format(Instant.ofEpochMilli(startedAtMs).atZone(ZoneId.systemDefault()));
    }

    public String durationLabel() {
        if (finishedAtMs == null) return "";
        long ms = finishedAtMs - startedAtMs;
        if (ms < 1000) return ms + " ms";
        if (ms < 60_000) return String.format(Locale.ROOT, "%.1f s", ms / 1000.0);
        return String.format(Locale.ROOT, "%d min %02d s", ms / 60_000, ms / 1000 % 60);
    }
}
