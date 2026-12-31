package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.JDBCType;
import java.util.ArrayList;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class JdbcParametersTest {

    @Test
    void ofKeepsOrderAndNulls() {
        assertThat(JdbcUtils.JdbcParameters.of("a", null, 3).values()).containsExactly("a", null, 3);
        assertThat(JdbcUtils.JdbcParameters.of((Object) null).values()).containsExactly((Object) null);
    }

    @Test
    void treatsNullAsEmpty() {
        assertThat(new JdbcUtils.JdbcParameters(null).values()).isEmpty();
        assertThat(JdbcUtils.JdbcParameters.of((Object[]) null).values()).isEmpty();
        assertThat(JdbcUtils.JdbcParameters.none().values()).isEmpty();
    }

    @Test
    void copiesTheInputIntoAnUnmodifiableList() {
        var source = new ArrayList<>(Arrays.<Object>asList("a", null));
        var parameters = new JdbcUtils.JdbcParameters(source);
        source.clear();

        assertThat(parameters.values()).containsExactly("a", null);
        assertThatThrownBy(() -> parameters.values().add("b")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void typedRequiresATypeButNotAValue() {
        var typed = JdbcUtils.JdbcParameters.typed(JDBCType.VARCHAR, null);

        assertThat(typed.type()).isEqualTo(JDBCType.VARCHAR);
        assertThat(typed.value()).isNull();
        assertThatThrownBy(() -> JdbcUtils.JdbcParameters.typed(null, "x")).isInstanceOf(NullPointerException.class);
    }
}
