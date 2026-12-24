package tungnn.tutor.java.tool.subtitle.core.format;

import java.time.Duration;

final class CueTextUtils {

    private CueTextUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    static String timestamp(Duration time, char millisSeparator) {
        return "%02d:%02d:%02d%c%03d"
                .formatted(
                        time.toHours(),
                        time.toMinutesPart(),
                        time.toSecondsPart(),
                        millisSeparator,
                        time.toMillisPart());
    }

    // a blank line ends a cue in both formats
    static String withoutBlankLines(String text) {
        return text.replaceAll("\\R(\\h*\\R)+", "\n");
    }
}
