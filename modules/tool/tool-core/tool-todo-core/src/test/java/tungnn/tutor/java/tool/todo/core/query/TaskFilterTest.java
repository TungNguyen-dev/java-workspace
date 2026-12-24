package tungnn.tutor.java.tool.todo.core.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.todo.core.model.Task;
import tungnn.tutor.java.tool.todo.core.parse.TaskLineParser;
import tungnn.tutor.java.tool.todo.core.query.TaskFilter.Scope;

class TaskFilterTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 10);

    private static Task task(String line) {
        return new TaskLineParser(null).parse(line, "work/Plan.md", 1).orElseThrow();
    }

    @Test
    void shouldSelectByScope() {
        var open = task("- [/] open");
        var cancelled = task("- [-] cancelled");

        assertThat(TaskFilter.openTasks().matches(open, TODAY)).isTrue();
        assertThat(TaskFilter.openTasks().matches(cancelled, TODAY)).isFalse();
        assertThat(new TaskFilter(Scope.DONE, null, false, null, null, null).matches(cancelled, TODAY))
                .isTrue();
        assertThat(new TaskFilter(null, null, false, null, null, null).matches(cancelled, TODAY))
                .isFalse();
    }

    @Test
    void shouldTreatOnlyPastDueDatesAsOverdue() {
        var filter = new TaskFilter(Scope.ALL, null, true, null, null, null);

        assertThat(filter.matches(task("- [ ] late 📅 2026-06-09"), TODAY)).isTrue();
        assertThat(filter.matches(task("- [ ] today 📅 2026-06-10"), TODAY)).isFalse();
        assertThat(filter.matches(task("- [x] done 📅 2026-06-09"), TODAY)).isFalse();
        assertThat(filter.matches(task("- [ ] undated"), TODAY)).isFalse();
    }

    @Test
    void shouldCombineTagPathAndTextConditions() {
        var task = task("- [ ] Write the Report #Work");

        assertThat(new TaskFilter(Scope.OPEN, null, false, "#work", "work/", "report").matches(task, TODAY))
                .isTrue();
        assertThat(new TaskFilter(Scope.OPEN, null, false, "home", null, null).matches(task, TODAY))
                .isFalse();
        assertThat(new TaskFilter(Scope.OPEN, null, false, null, "home/", null).matches(task, TODAY))
                .isFalse();
    }

    @Test
    void shouldOrderByDueDateThenPriorityWithUndatedTasksLast() {
        var undated = task("- [ ] undated 🔺");
        var low = task("- [ ] low 🔽 📅 2026-06-01");
        var high = task("- [ ] high ⏫ 📅 2026-06-01");

        assertThat(Stream.of(undated, low, high).sorted(TaskFilter.ORDER)).containsExactly(high, low, undated);
    }

    @Test
    void shouldParseTheScopeNameAndRejectAnUnknownOne() {
        assertThat(Scope.parse(" done ")).isEqualTo(Scope.DONE);
        assertThatThrownBy(() -> Scope.parse("later")).hasMessageStartingWith("Unknown status: later");
    }
}
