package tungnn.tutor.java.tool.hub.plugin.docstrans;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TransSupportTest {

    @Test
    void shouldTurnTypedInstructionsIntoUnnamedOptions() {
        assertThat(TransSupport.options(null).instructions()).isEmpty();
        assertThat(TransSupport.options("  ").instructions()).isEmpty();
        assertThat(TransSupport.options(" keep numbers ").instructions()).containsExactly("keep numbers");
        assertThat(TransSupport.options(" keep numbers ").profile()).isNull();
    }
}
