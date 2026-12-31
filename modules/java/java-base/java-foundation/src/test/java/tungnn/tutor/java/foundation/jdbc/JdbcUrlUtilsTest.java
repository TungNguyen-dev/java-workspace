package tungnn.tutor.java.foundation.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JdbcUrlUtilsTest {

    @Test
    void masksPasswordParameters() {
        assertThat(ConnectionUtils.JdbcUrlUtils.maskPassword("jdbc:postgresql://h/db?user=u&Password=secret&ssl=true"))
                .isEqualTo("jdbc:postgresql://h/db?user=u&Password=***&ssl=true");
        assertThat(ConnectionUtils.JdbcUrlUtils.maskPassword("jdbc:sqlserver://h;user=u; pwd = secret;encrypt=true"))
                .isEqualTo("jdbc:sqlserver://h;user=u; pwd =***;encrypt=true");
    }

    @Test
    void masksThePasswordBeforeTheHost() {
        assertThat(ConnectionUtils.JdbcUrlUtils.maskPassword("jdbc:mysql://u:secret@h:3306/db"))
                .isEqualTo("jdbc:mysql://u:***@h:3306/db");
    }

    @Test
    void masksTheOraclePassword() {
        assertThat(ConnectionUtils.JdbcUrlUtils.maskPassword("jdbc:oracle:thin:u/secret@//h:1521/service"))
                .isEqualTo("jdbc:oracle:thin:u/***@//h:1521/service");
    }

    @Test
    void leavesAUrlWithoutPasswordUnchanged() {
        var url = "jdbc:postgresql://h:5432/db?user=u&currentSchema=s";

        assertThat(ConnectionUtils.JdbcUrlUtils.maskPassword(url)).isEqualTo(url);
    }
}
