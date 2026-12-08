package tungnn.tutor.java.tool.todo.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TaskRefTest {

    @Test
    void shouldRoundTripAnIdWhosePathContainsSeparators() {
        var ref = TaskRef.of("notes/a:b#c.md", 12, "- [ ] task");

        assertThat(TaskRef.parse(ref.toString())).isEqualTo(ref);
    }

    @Test
    void shouldKeepTheLineHashStable() {
        // ids handed out earlier must keep resolving, so the hash format cannot drift
        assertThat(TaskRef.hashOf("abc")).isEqualTo("ba7816");
    }

    @Test
    void shouldRejectAMalformedId() {
        assertThatThrownBy(() -> TaskRef.parse("a.md")).hasMessageStartingWith("Invalid task id");
        assertThatThrownBy(() -> TaskRef.parse("a.md:x#123456")).hasMessageContaining("line is not a number");
    }
}
