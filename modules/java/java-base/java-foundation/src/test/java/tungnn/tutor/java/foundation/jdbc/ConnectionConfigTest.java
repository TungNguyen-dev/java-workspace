package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ConnectionConfigTest {

    @Test
    void urlAndUserMustNotBeBlank() {
        assertThatThrownBy(() -> new ConnectionUtils.ConnectionConfig(null, "u", "p", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("url must not be blank");
        assertThatThrownBy(() -> new ConnectionUtils.ConnectionConfig(" ", "u", "p", null))
                .hasMessage("url must not be blank");
        assertThatThrownBy(() -> new ConnectionUtils.ConnectionConfig("jdbc:x", null, "p", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("user must not be blank");
        assertThatThrownBy(() -> new ConnectionUtils.ConnectionConfig("jdbc:x", " ", "p", null))
                .hasMessage("user must not be blank");
    }

    @Test
    void toStringHidesThePasswordAlsoInTheUrl() {
        var config = new ConnectionUtils.ConnectionConfig(
                "jdbc:postgresql://h/db?user=u&password=secret", "u", "secret", null);

        assertThat(config.toString())
                .contains("url=jdbc:postgresql://h/db?user=u&password=***", "password=***, schema=null")
                .doesNotContain("secret");
    }

    @Test
    void toStringShowsAMissingPassword() {
        assertThat(new ConnectionUtils.ConnectionConfig("jdbc:x", "u", null, "s").toString())
                .isEqualTo("ConnectionConfig[url=jdbc:x, user=u, password=null, schema=s]");
    }
}
