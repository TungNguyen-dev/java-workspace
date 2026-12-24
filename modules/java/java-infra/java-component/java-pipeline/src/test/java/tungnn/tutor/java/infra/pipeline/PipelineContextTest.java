package tungnn.tutor.java.infra.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PipelineContextTest {

    private static final ContextKey<String> NAME = ContextKey.of("name", String.class);

    @Test
    void shouldReturnWhatWasStoredUnderTheKey() {
        var ctx = new PipelineContext("run").put(NAME, "book");

        assertThat(ctx.get(NAME)).contains("book");
        assertThat(ctx.require(NAME)).isEqualTo("book");
        assertThat(ctx.runId()).isEqualTo("run");
    }

    @Test
    void shouldBeEmptyForAMissingKeyAndFailOnRequire() {
        var ctx = new PipelineContext("run");

        assertThat(ctx.get(NAME)).isEmpty();
        assertThatThrownBy(() -> ctx.require(NAME))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("name");
    }

    @Test
    void shouldRemoveAValue() {
        var ctx = new PipelineContext("run").put(NAME, "book");

        assertThat(ctx.remove(NAME)).contains("book");
        assertThat(ctx.get(NAME)).isEmpty();
    }

    @Test
    void shouldTellKeysWithTheSameNameButAnotherTypeApart() {
        var other = ContextKey.of("name", Integer.class);
        var ctx = new PipelineContext("run").put(NAME, "book");

        assertThat(ctx.get(other)).isEmpty();
    }
}
