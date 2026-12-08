package tungnn.tutor.java.tool.hub.plugin.docstrans;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TransSupportTest {

    @Test
    void shouldTurnTypedInstructionsIntoAProfile() {
        assertThat(TransSupport.instructionsContext(null)).isNull();
        assertThat(TransSupport.instructionsContext("  ")).isNull();
        assertThat(TransSupport.instructionsContext(" keep numbers ").profile().instructions())
                .containsExactly("keep numbers");
    }
}
