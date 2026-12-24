package tungnn.tutor.java.tool.subtitle.core;

import java.time.Duration;
import java.util.Objects;

public record Cue(Duration start, Duration end, String text) {

    public Cue {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        Objects.requireNonNull(text, "text must not be null");
        if (start.isNegative() || end.compareTo(start) < 0) {
            throw new IllegalArgumentException("Invalid cue time range: " + start + " to " + end);
        }
        text = text.strip();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Cue text must not be blank");
        }
    }
}
