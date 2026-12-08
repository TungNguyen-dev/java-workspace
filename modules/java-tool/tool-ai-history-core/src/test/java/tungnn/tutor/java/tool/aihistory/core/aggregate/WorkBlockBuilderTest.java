package tungnn.tutor.java.tool.aihistory.core.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.aihistory.core.model.HistoryEvent;
import tungnn.tutor.java.tool.aihistory.core.model.ToolKind;
import tungnn.tutor.java.tool.aihistory.core.model.WorkBlock;

class WorkBlockBuilderTest {

    private final WorkBlockBuilder builder =
            new WorkBlockBuilder(Duration.ofMinutes(30), 3, List.of(), Path.of("/home/u"));

    private static HistoryEvent event(String time, HistoryEvent.Kind kind, String text, String file) {
        return new HistoryEvent(
                ToolKind.CLAUDE_CODE, "s1", Instant.parse(time), "/work/demo", "main", "m1", kind, text, file);
    }

    private static HistoryEvent prompt(String time, String text) {
        return event(time, HistoryEvent.Kind.PROMPT, text, null);
    }

    @Test
    void shouldStartANewBlockAfterTheIdleGap() {
        var blocks = builder.build(List.of(
                prompt("2026-06-10T01:00:00Z", "a"),
                prompt("2026-06-10T01:30:00Z", "b"),
                prompt("2026-06-10T02:01:00Z", "c")));

        assertThat(blocks).extracting(WorkBlock::promptCount).containsExactly(2, 1);
    }

    @Test
    void shouldSamplePromptsKeepingTheFirstAndLast() {
        var blocks = builder.build(List.of(
                prompt("2026-06-10T01:00:00Z", "1"),
                prompt("2026-06-10T01:01:00Z", "2"),
                prompt("2026-06-10T01:02:00Z", "3"),
                prompt("2026-06-10T01:03:00Z", "4"),
                prompt("2026-06-10T01:04:00Z", "5")));

        assertThat(blocks.getFirst().prompts()).containsExactly("1", "3", "5");
    }

    @Test
    void shouldDropIdleBlocksAndInternalFiles() {
        var blocks = builder.build(List.of(
                event("2026-06-10T01:00:00Z", HistoryEvent.Kind.ACTIVITY, null, null),
                event("2026-06-10T03:00:00Z", HistoryEvent.Kind.EDIT, null, "/home/u/.claude/plans/p.md"),
                event("2026-06-10T03:01:00Z", HistoryEvent.Kind.EDIT, null, "/home/u/notes/n.md")));

        assertThat(blocks).singleElement().extracting(WorkBlock::files).isEqualTo(List.of("~/notes/n.md"));
    }

    @Test
    void shouldCutTheDayInTheLocalZone() {
        var clock = Clock.fixed(Instant.parse("2026-06-10T10:00:00Z"), ZoneId.of("Asia/Saigon"));

        var window = TimeWindow.of("2026-06-10", null, null, clock);

        assertThat(window.contains(Instant.parse("2026-06-09T17:00:00Z"))).isTrue();
        assertThat(window.contains(Instant.parse("2026-06-10T17:00:00Z"))).isFalse();
    }
}
