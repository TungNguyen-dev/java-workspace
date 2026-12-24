package tungnn.tutor.java.tool.textcorrection;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class CorrectionReportUtilsTest {

    @Test
    void shouldNumberBlocksFromOneAndKeepEachSideOnOneLine() {
        var report = CorrectionReportUtils.render(List.of(new CorrectionFix(0, "teh\nline", "the\r\n\r\nline")));

        assertThat(report)
                .isEqualTo(
                        "# Corrections\n\nBlocks changed: 1\n\n## Block 1\n\n- Before: teh line\n- After: the line\n");
    }

    @Test
    void shouldReportThatNothingChanged() {
        assertThat(CorrectionReportUtils.render(List.of())).isEqualTo("# Corrections\n\nBlocks changed: 0\n");
    }
}
