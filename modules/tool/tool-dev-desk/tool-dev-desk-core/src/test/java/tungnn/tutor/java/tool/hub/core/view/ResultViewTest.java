package tungnn.tutor.java.tool.hub.core.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ResultViewTest {
    private static ResultView of(long size, long ms) {
        return new ResultView(ResultView.Kind.FILE, null, List.of(), List.of(), "t", "f", size, null, ms);
    }

    @Test
    void elapsedLabelPicksUnit() {
        assertEquals("850 ms", of(0, 850).elapsedLabel());
        assertEquals("12.3 s", of(0, 12_300).elapsedLabel());
        assertEquals("3 min 05 s", of(0, 185_000).elapsedLabel());
    }

    @Test
    void sizeLabelPicksUnit() {
        assertEquals("512 bytes", of(512, 0).sizeLabel());
        assertEquals("12.4 KB", of(12_700, 0).sizeLabel());
        assertEquals("3.0 MB", of(3 * 1024 * 1024, 0).sizeLabel());
    }
}
