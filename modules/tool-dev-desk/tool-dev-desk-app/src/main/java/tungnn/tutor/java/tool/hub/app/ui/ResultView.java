package tungnn.tutor.java.tool.hub.app.ui;

import java.util.List;
import java.util.Locale;

public record ResultView(
        Kind kind,
        String text,
        List<String> columns,
        List<List<String>> rows,
        String downloadToken,
        String filename,
        long size,
        String message,
        long elapsedMs,
        // boxed because runs stored before this component existed have no value for it
        Boolean partial) {
    public ResultView(
            Kind kind,
            String text,
            List<String> columns,
            List<List<String>> rows,
            String downloadToken,
            String filename,
            long size,
            String message,
            long elapsedMs) {
        this(kind, text, columns, rows, downloadToken, filename, size, message, elapsedMs, false);
    }

    public ResultView asPartial() {
        return new ResultView(
                kind, text, columns, rows, downloadToken, filename, size, message, elapsedMs, true);
    }

    public boolean textual() {
        return kind == Kind.TEXT || kind == Kind.JSON || kind == Kind.EMPTY;
    }

    public String elapsedLabel() {
        if (elapsedMs < 1000) return elapsedMs + " ms";
        if (elapsedMs < 60_000) return String.format(Locale.ROOT, "%.1f s", elapsedMs / 1000.0);
        long totalSeconds = elapsedMs / 1000;
        return String.format(Locale.ROOT, "%d min %02d s", totalSeconds / 60, totalSeconds % 60);
    }

    public String sizeLabel() {
        if (size < 1024) return size + " bytes";
        if (size < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", size / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", size / (1024.0 * 1024.0));
    }

    public enum Kind {
        EMPTY,
        TEXT,
        JSON,
        TABLE,
        FILE
    }
}
