package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class JdbcParametersTest {

    @Test
    void ofNumbersPositionsFromOneAndKeepsNulls() {
        var parameters = JdbcParameters.of("a", null, 3);

        assertThat(parameters.parameters())
                .extracting(JdbcParameters.Parameter::pos, JdbcParameters.Parameter::value)
                .containsExactly(
                        org.assertj.core.api.Assertions.tuple(1, "a"),
                        org.assertj.core.api.Assertions.tuple(2, null),
                        org.assertj.core.api.Assertions.tuple(3, 3));
    }

    @Test
    void copiesInputAndTreatsNullAsEmpty() {
        var source = new ArrayList<>(Arrays.asList(new JdbcParameters.Parameter(1, null, null)));
        var parameters = new JdbcParameters(source);
        source.clear();

        assertThat(parameters.parameters()).hasSize(1);
        assertThat(new JdbcParameters(null).parameters()).isEmpty();
    }

    @Test
    void rejectsNonPositivePosition() {
        assertThatThrownBy(() -> new JdbcParameters.Parameter(0, null, "x"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
