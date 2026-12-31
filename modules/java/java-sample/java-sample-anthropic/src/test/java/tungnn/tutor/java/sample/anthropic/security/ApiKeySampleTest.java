package tungnn.tutor.java.sample.anthropic.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ApiKeySampleTest {

    private static final String FAKE_KEY = "sk-ant-test-not-a-real-key-abcd";

    @Test
    void readsTheKeyFromTheEnvironmentOnly() {
        assertThat(ApiKeySample.load(name -> FAKE_KEY)).isEqualTo(FAKE_KEY);
        assertThatThrownBy(() -> ApiKeySample.load(name -> null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ApiKeySample.load(name -> " ")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void neverPutsTheWholeKeyInALog() {
        assertThat(ApiKeySample.mask(FAKE_KEY)).isEqualTo("****abcd");
        assertThat(ApiKeySample.mask("short")).isEqualTo("****");
        assertThat(ApiKeySample.redact("401 for key " + FAKE_KEY + ".")).isEqualTo("401 for key ****abcd.");
    }
}
